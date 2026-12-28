/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * Framing of the shared image field torg/images/imageField.jte (ADR-042, concept accessability.adoc), an ES module.
 * Without this script the framing inputs stay disabled and hidden, nothing is sent, and the stored framing stays.
 *
 * - The framing ([data-torg-image-framing]) becomes visible and its inputs are enabled. A radio group switches between
 *   the focal point (default) and the frame; switching keeps both values, and both are sent.
 * - Focal point: a marker button on the preview. A click or a drag on the image places it; with the focus on the
 *   marker the arrow keys move it by 1 % (with Shift by 10 %). Two number inputs (percent) hold the values.
 * - Frame: a <cropper-selection> of Cropper.js 2 (WebJar cropperjs, loaded on first use) that the pointer moves and
 *   resizes, with presets of the aspect ratio. Four number inputs (percent of the image) are kept in sync both ways.
 *   The keyboard control of Cropper.js is on only while the selection has the focus (Cropper.js issue #1192).
 * - The browser never sends a cut image: only the framing values go with the form, and the original stays.
 * - Status messages go through the bubbling DOM event "torg:announce" (detail.message), like those of the image field.
 */
const FRAMING = '[data-torg-image-framing]';
const FIELD = '[data-torg-image-field]';
const ANNOUNCE_EVENT = 'torg:announce';
const STEP = 1;
const BIG_STEP = 10;
const MAX_STAGE_HEIGHT = 320;
const DEFAULT_COVERAGE = 0.8;
const ANNOUNCE_DELAY_MS = 400;
const STORED_IMAGE = /\/images\/[0-9a-f-]{36}$/i;
const CROPPER_ELEMENTS = ['CropperCanvas', 'CropperImage', 'CropperSelection', 'CropperHandle', 'CropperGrid',
    'CropperCrosshair', 'CropperShade'];
const RESIZE_ACTIONS = ['n-resize', 'e-resize', 's-resize', 'w-resize', 'ne-resize', 'nw-resize', 'se-resize',
    'sw-resize'];

let cropperModule = null;

function format(template, args) {
    return String(template || '').replace(/\{(\d+)}/g, (match, index) => {
        const value = args[Number(index)];
        return value == null ? match : String(value);
    });
}

function clamp(value, min, max) {
    return Math.max(min, Math.min(max, value));
}

function round(value) {
    return Math.round(value * 10) / 10;
}

function announce(element, message) {
    if (message) {
        element.dispatchEvent(new CustomEvent(ANNOUNCE_EVENT, {bubbles: true, cancelable: true, detail: {message}}));
    }
}

function loadCropper(framing) {
    if (!cropperModule) {
        const url = framing.getAttribute('data-cropper')
            || new URL('../../webjars/cropperjs/dist/cropper.esm.min.js', import.meta.url).href;
        cropperModule = import(url).then((module) => {
            CROPPER_ELEMENTS.forEach((name) => module[name] && module[name].$define());
            return module;
        });
    }
    return cropperModule;
}

class Framing {
    constructor(element) {
        this.element = element;
        this.field = element.closest(FIELD);
        this.inputs = {};
        ['focal-x', 'focal-y', 'crop-x', 'crop-y', 'crop-width', 'crop-height'].forEach((key) => {
            this.inputs[key] = element.querySelector(`[data-framing="${key}"]`);
        });
        this.stage = element.querySelector('[data-framing-stage]');
        this.announceTimer = null;
        this.canvas = null;
        this.selection = null;
        this.syncing = false;
    }

    init() {
        this.element.hidden = false;
        this.element.querySelectorAll('input, button').forEach((control) => {
            control.disabled = false;
        });
        this.element.addEventListener('change', (event) => {
            if (event.target.matches('input[type="radio"]')) {
                this.showMode(true);
            }
        });
        Object.entries(this.inputs).forEach(([key, input]) => input.addEventListener('input', () => {
            if (key.startsWith('focal')) {
                this.placeMarker();
            } else {
                this.selectionFromInputs();
            }
        }));
        this.element.querySelectorAll('[data-aspect]').forEach((button) => button.addEventListener('click', () => {
            this.setAspect(button.getAttribute('data-aspect'), button.textContent.trim());
        }));
        const reset = this.element.querySelector('[data-framing-reset]');
        if (reset) {
            reset.addEventListener('click', () => this.resetFrame(true));
        }
        if (this.field) {
            this.field.addEventListener('change', (event) => {
                if (event.target.matches('input[type="file"]')) {
                    // A new image starts without framing.
                    this.setValue('focal-x', 50);
                    this.setValue('focal-y', 50);
                    ['crop-x', 'crop-y', 'crop-width', 'crop-height'].forEach((key) => this.setValue(key, ''));
                    window.setTimeout(() => this.render(), 0);
                }
            });
        }
        window.addEventListener('resize', () => this.render());
        this.loadStored().then(() => this.render());
    }

    mode() {
        const checked = this.element.querySelector('input[type="radio"]:checked');
        return checked ? checked.value : 'FOCAL_POINT';
    }

    value(key) {
        const number = parseFloat(this.inputs[key].value);
        return Number.isNaN(number) ? null : number;
    }

    setValue(key, value) {
        this.inputs[key].value = value === '' || value == null ? '' : String(round(value));
    }

    imageSource() {
        const img = this.field ? this.field.querySelector('[id$="-preview"] img') : null;
        return img ? img.getAttribute('src') : null;
    }

    loadStored() {
        const src = this.imageSource();
        if (!src || !STORED_IMAGE.test(src) || this.element.hasAttribute('data-framing-known')) {
            return Promise.resolve();
        }
        return fetch(src + '/framing', {headers: {Accept: 'application/json'}})
            .then((answer) => (answer.ok ? answer.json() : null))
            .then((stored) => {
                if (!stored) {
                    return;
                }
                this.setValue('focal-x', stored.focalX * 100);
                this.setValue('focal-y', stored.focalY * 100);
                if (stored.cropX != null) {
                    this.setValue('crop-x', stored.cropX * 100);
                    this.setValue('crop-y', stored.cropY * 100);
                    this.setValue('crop-width', stored.cropWidth * 100);
                    this.setValue('crop-height', stored.cropHeight * 100);
                }
                const radio = this.element.querySelector(`input[type="radio"][value="${stored.mode}"]`);
                if (radio) {
                    radio.checked = true;
                }
            })
            .catch(() => undefined);
    }

    showMode(announceIt) {
        const mode = this.mode();
        this.element.querySelectorAll('[data-framing-panel]').forEach((panel) => {
            panel.hidden = panel.getAttribute('data-framing-panel') !== mode;
        });
        if (announceIt) {
            const label = this.element.querySelector('input[type="radio"]:checked + label');
            announce(this.element, format(this.element.getAttribute('data-text-mode'),
                [label ? label.textContent.trim() : mode]));
        }
        this.render();
    }

    render() {
        const mode = this.mode();
        this.element.querySelectorAll('[data-framing-panel]').forEach((panel) => {
            panel.hidden = panel.getAttribute('data-framing-panel') !== mode;
        });
        const src = this.imageSource();
        this.stage.replaceChildren();
        this.canvas = null;
        this.selection = null;
        if (!src) {
            const note = document.createElement('p');
            note.className = 'form-text mb-0';
            note.textContent = this.element.getAttribute('data-text-no-image') || '';
            this.stage.append(note);
            return;
        }
        if (mode === 'FRAME') {
            this.renderFrame(src);
        } else {
            this.renderFocal(src);
        }
    }

    renderFocal(src) {
        const box = document.createElement('div');
        box.className = 'torg-focal-stage';
        box.style.cssText = 'position:relative;display:inline-block;max-width:100%;touch-action:none;';
        const img = document.createElement('img');
        img.src = src;
        img.alt = '';
        img.draggable = false;
        img.style.cssText = `display:block;max-width:100%;max-height:${MAX_STAGE_HEIGHT}px;cursor:crosshair;`;
        const marker = document.createElement('button');
        marker.type = 'button';
        marker.className = 'torg-focal-marker';
        marker.setAttribute('data-framing-marker', '');
        marker.style.cssText = 'position:absolute;width:1.75rem;height:1.75rem;margin:0;padding:0;'
            + 'transform:translate(-50%,-50%);border-radius:50%;border:3px solid #fff;'
            + 'box-shadow:0 0 0 2px #000,inset 0 0 0 2px #000;background:rgba(0,0,0,0.25);cursor:move;';
        box.append(img, marker);
        this.stage.append(box);
        this.marker = marker;
        this.placeMarker();

        const placeAt = (event) => {
            const rect = img.getBoundingClientRect();
            this.setValue('focal-x', clamp((event.clientX - rect.left) / rect.width * 100, 0, 100));
            this.setValue('focal-y', clamp((event.clientY - rect.top) / rect.height * 100, 0, 100));
            this.placeMarker();
        };
        box.addEventListener('pointerdown', (event) => {
            event.preventDefault();
            box.setPointerCapture(event.pointerId);
            placeAt(event);
            marker.focus();
            const move = (moveEvent) => placeAt(moveEvent);
            const up = () => {
                box.removeEventListener('pointermove', move);
                box.removeEventListener('pointerup', up);
                this.announceMarker();
            };
            box.addEventListener('pointermove', move);
            box.addEventListener('pointerup', up);
        });
        marker.addEventListener('keydown', (event) => {
            const step = event.shiftKey ? BIG_STEP : STEP;
            const moves = {ArrowLeft: [-step, 0], ArrowRight: [step, 0], ArrowUp: [0, -step], ArrowDown: [0, step]};
            const delta = moves[event.key];
            if (!delta) {
                return;
            }
            event.preventDefault();
            this.setValue('focal-x', clamp((this.value('focal-x') ?? 50) + delta[0], 0, 100));
            this.setValue('focal-y', clamp((this.value('focal-y') ?? 50) + delta[1], 0, 100));
            this.placeMarker();
            this.announceMarker();
        });
    }

    markerText() {
        return format(this.element.getAttribute('data-text-marker'),
            [round(this.value('focal-x') ?? 50), round(this.value('focal-y') ?? 50)]);
    }

    placeMarker() {
        if (!this.marker || !this.marker.isConnected) {
            return;
        }
        this.marker.style.left = `${clamp(this.value('focal-x') ?? 50, 0, 100)}%`;
        this.marker.style.top = `${clamp(this.value('focal-y') ?? 50, 0, 100)}%`;
        this.marker.setAttribute('aria-label', this.markerText());
    }

    announceMarker() {
        window.clearTimeout(this.announceTimer);
        this.announceTimer = window.setTimeout(() => announce(this.element, this.markerText()), ANNOUNCE_DELAY_MS);
    }

    renderFrame(src) {
        const probe = new Image();
        probe.onload = () => {
            const ratio = probe.naturalWidth / probe.naturalHeight || 1;
            const width = Math.min(this.stage.clientWidth || probe.naturalWidth, MAX_STAGE_HEIGHT * ratio,
                probe.naturalWidth);
            const height = width / ratio;
            loadCropper(this.element).then(() => this.buildCropper(src, width, height));
        };
        probe.src = src;
    }

    buildCropper(src, width, height) {
        if (this.mode() !== 'FRAME') {
            return;
        }
        const canvas = document.createElement('cropper-canvas');
        canvas.setAttribute('background', '');
        canvas.style.cssText = `width:${width}px;height:${height}px;max-width:100%;`;
        const image = document.createElement('cropper-image');
        image.setAttribute('src', src);
        image.setAttribute('alt', '');
        image.setAttribute('initial-center-size', 'cover');
        const shade = document.createElement('cropper-shade');
        shade.setAttribute('hidden', '');
        const selection = document.createElement('cropper-selection');
        selection.setAttribute('movable', '');
        selection.setAttribute('resizable', '');
        selection.setAttribute('outlined', '');
        selection.setAttribute('tabindex', '0');
        selection.setAttribute('role', 'group');
        selection.setAttribute('aria-label', this.element.getAttribute('data-text-frame') || '');
        const grid = document.createElement('cropper-grid');
        grid.setAttribute('role', 'grid');
        grid.setAttribute('covered', '');
        const move = document.createElement('cropper-handle');
        move.setAttribute('action', 'move');
        move.setAttribute('theme-color', 'rgba(255, 255, 255, 0.35)');
        selection.append(grid, move);
        RESIZE_ACTIONS.forEach((action) => {
            const handle = document.createElement('cropper-handle');
            handle.setAttribute('action', action);
            selection.append(handle);
        });
        canvas.append(image, shade, selection);
        this.stage.replaceChildren(canvas);
        this.canvas = canvas;
        this.selection = selection;
        this.size = {width, height};

        // The keyboard control of Cropper.js listens on the whole document: on only while the selection has the focus.
        selection.addEventListener('focus', () => selection.setAttribute('keyboard', ''));
        selection.addEventListener('blur', () => selection.removeAttribute('keyboard'));
        selection.addEventListener('change', (event) => {
            const {x, y, width: w, height: h} = event.detail;
            if (!(w > 0 && h > 0)) {
                // A new selection reports an empty frame before it gets the values, for example after a resize.
                return;
            }
            if (x < 0 || y < 0 || x + w > this.size.width + 0.5 || y + h > this.size.height + 0.5) {
                event.preventDefault();
                return;
            }
            if (!this.syncing) {
                this.setValue('crop-x', x / this.size.width * 100);
                this.setValue('crop-y', y / this.size.height * 100);
                this.setValue('crop-width', w / this.size.width * 100);
                this.setValue('crop-height', h / this.size.height * 100);
            }
        });
        if (this.value('crop-width') && this.value('crop-height')) {
            window.requestAnimationFrame(() => this.selectionFromInputs());
        } else {
            window.requestAnimationFrame(() => this.completeFrame());
        }
    }

    selectionFromInputs() {
        if (!this.selection) {
            return;
        }
        const x = clamp(this.value('crop-x') ?? 0, 0, 100);
        const y = clamp(this.value('crop-y') ?? 0, 0, 100);
        const w = clamp(this.value('crop-width') ?? 0, 0, 100 - x);
        const h = clamp(this.value('crop-height') ?? 0, 0, 100 - y);
        if (!w || !h) {
            return;
        }
        this.syncing = true;
        try {
            this.selection.$change(x / 100 * this.size.width, y / 100 * this.size.height,
                w / 100 * this.size.width, h / 100 * this.size.height);
        } finally {
            this.syncing = false;
        }
    }

    /** The default frame for the values that are still empty: the user may have typed some while the frame was built. */
    completeFrame() {
        const margin = (1 - DEFAULT_COVERAGE) / 2 * 100;
        [['crop-x', 'crop-width'], ['crop-y', 'crop-height']].forEach(([start, length]) => {
            const typed = this.value(length);
            if (this.value(start) == null) {
                this.setValue(start, typed == null ? margin : clamp(margin, 0, Math.max(0, 100 - typed)));
            }
            if (typed == null) {
                this.setValue(length, clamp(100 - this.value(start), 0, DEFAULT_COVERAGE * 100));
            }
        });
        this.selectionFromInputs();
    }

    resetFrame(announceIt) {
        const margin = (1 - DEFAULT_COVERAGE) / 2 * 100;
        this.setValue('crop-x', margin);
        this.setValue('crop-y', margin);
        this.setValue('crop-width', DEFAULT_COVERAGE * 100);
        this.setValue('crop-height', DEFAULT_COVERAGE * 100);
        if (this.selection) {
            this.selection.removeAttribute('aspect-ratio');
            this.selectionFromInputs();
        }
        if (announceIt) {
            const reset = this.element.querySelector('[data-framing-reset]');
            announce(this.element, reset ? reset.textContent.trim() : '');
        }
    }

    setAspect(value, label) {
        const parts = String(value || '').split('/').map(Number);
        const ratio = parts.length === 2 && parts[0] > 0 && parts[1] > 0 ? parts[0] / parts[1] : NaN;
        if (Number.isNaN(ratio)) {
            if (this.selection) {
                this.selection.removeAttribute('aspect-ratio');
            }
        } else {
            // Fit the largest frame of the ratio around the centre of the current frame.
            const imageRatio = this.size ? this.size.width / this.size.height : 1;
            const x = this.value('crop-x') ?? 10;
            const y = this.value('crop-y') ?? 10;
            const w = this.value('crop-width') ?? 80;
            const h = this.value('crop-height') ?? 80;
            let width = w;
            let height = w * imageRatio / ratio;
            if (height > 100) {
                height = 100;
                width = height * ratio / imageRatio;
            }
            this.setValue('crop-width', width);
            this.setValue('crop-height', height);
            this.setValue('crop-x', clamp(x + w / 2 - width / 2, 0, 100 - width));
            this.setValue('crop-y', clamp(y + h / 2 - height / 2, 0, 100 - height));
            if (this.selection) {
                this.selection.setAttribute('aspect-ratio', String(ratio));
                this.selectionFromInputs();
            }
        }
        announce(this.element, format(this.element.getAttribute('data-text-aspect'), [label]));
    }
}

function enhance(root) {
    const scope = root && root.querySelectorAll ? root : document;
    scope.querySelectorAll(FRAMING).forEach((element) => {
        if (!element.hasAttribute('data-torg-framing-ready')) {
            element.setAttribute('data-torg-framing-ready', '');
            new Framing(element).init();
        }
    });
}

document.addEventListener('htmx:load', (event) => enhance(event.target));
if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => enhance(document));
} else {
    enhance(document);
}
