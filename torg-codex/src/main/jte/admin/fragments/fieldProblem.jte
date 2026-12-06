@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Input input

@if(input.invalid())
    <div class="invalid-feedback d-block" id="${input.problemId()}" data-field-problem="${input.id()}">
        @for(var problem : input.problems())
            <span class="d-block">${problem}</span>
        @endfor
    </div>
@endif
