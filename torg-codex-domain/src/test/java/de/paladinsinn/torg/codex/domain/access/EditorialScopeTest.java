package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Article;
import de.paladinsinn.torg.codex.domain.model.DifficultyNumber;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.VehicleWeapon;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.RecordComponent;
import java.lang.reflect.ParameterizedType;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EditorialScopeTest {
    private static final UUID ID = UUID.randomUUID();
    private static final EditorialScope.Grants A = grants("a");
    private static final EditorialScope.Grants AB = grants("a", "b");
    private static final EditorialScope.Grants CHIEF = new EditorialScope.Grants(true, Set.of());

    @Test
    void requiresEveryExactAssignmentEvenWithoutMarkers() {
        var shared = spell(Set.of("a", "b"), null, "plain");
        assertThat(AB.allows(shared)).isTrue();
        assertThat(A.allows(shared)).isFalse();
        assertThat(grants("a", "B").allows(shared)).isFalse();
        assertThat(grants().allows(spell(Set.of("core-rulebook"), null, "free"))).isFalse();
        assertThat(A.allows(spell(Set.of(" a "), null, null))).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"<IF:b>raw</IF>", "<IF:!b>raw</IF>"})
    void checksConditionsInNestedSource(String conditional) {
        var nested = spell(Set.of("a"), new DifficultyNumber("easy", conditional), "plain");
        assertThat(A.allows(nested)).isFalse();
        assertThat(AB.allows(nested)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Cosm", "Item", "Miracle", "MiracleList", "Perk", "PerkGroup", "Power", "PowerList",
            "Race", "Shard", "Spell", "SpellList", "Threat", "Vehicle"})
    void everyRawTextComponentRequiresItsConditionalGrant(String recordName) throws ReflectiveOperationException {
        var type = Class.forName(Spell.class.getPackageName() + "." + recordName).asSubclass(ProductBoundEntry.class);
        var components = type.getRecordComponents();
        var constructor = type.getDeclaredConstructor(Arrays.stream(components)
                .map(RecordComponent::getType).toArray(Class<?>[]::new));
        Object[] values = new Object[components.length];
        for (int i = 0; i < components.length; i++) {
            if (components[i].getName().equals("products")) {
                values[i] = Set.of("a");
            } else if (components[i].getType() == boolean.class) {
                values[i] = false;
            }
        }
        assertThat(A.allows(constructor.newInstance(values))).as(recordName).isTrue();
        String marker = "<IF:!b>other publication</IF>";
        for (int i = 0; i < components.length; i++) {
            Object marked = sampleSource(components[i], marker);
            if (marked != null) {
                values[i] = marked;
                var entry = constructor.newInstance(values);
                assertThat(A.allows(entry)).as("%s.%s", recordName, components[i].getName()).isFalse();
                assertThat(AB.allows(entry)).as("%s.%s", recordName, components[i].getName()).isTrue();
                values[i] = null;
            }
        }
    }

    private static Object sampleSource(RecordComponent component, String marker) {
        if (component.getName().equals("products")) {
            return null;
        }
        if (component.getType() == String.class) {
            return marker;
        }
        if (component.getType() == DifficultyNumber.class) {
            return new DifficultyNumber(null, marker);
        }
        if (component.getGenericType() instanceof ParameterizedType type) {
            var args = type.getActualTypeArguments();
            if (type.getRawType() == Map.class) {
                return args[1] == Integer.class ? Map.of(marker, 1) : Map.of("name", marker);
            }
            if (args[0] == String.class) {
                return type.getRawType() == Set.class ? Set.of(marker) : List.of(marker);
            }
            if (args[0] == VehicleWeapon.class) {
                return List.of(new VehicleWeapon(null, marker, null));
            }
        }
        return null;
    }

    @ParameterizedTest
    @ValueSource(strings = {"<IF:unmapped>legacy</IF>", "<IF:b>unclosed", "extra</IF>",
            "<IF:a><IF:b>nested</IF></IF>", "<IF:!?>unknown</IF>", "<if:b>legacy</if>", "<IF :b>truncated"})
    void unknownOrAmbiguousScopeIsChiefOnly(String source) {
        var legacy = spell(Set.of("a"), null, source);
        assertThat(AB.allows(legacy)).isFalse();
        assertThat(CHIEF.allows(legacy)).isTrue();
    }

    @Test
    void requiresAnAssignmentAndChecksBothSavedAndProposedState() {
        var orphan = spell(Set.of(), null, "");
        var inScope = spell(Set.of("a"), null, "");
        var foreign = spell(Set.of("a"), null, "<IF:b>foreign</IF>");
        assertThat(A.allows(orphan)).isFalse();
        assertThat(CHIEF.allows(orphan)).isTrue();
        assertThat(A.allowsChange(foreign, inScope)).isFalse();
        assertThat(A.allowsChange(inScope, foreign)).isFalse();
        assertThat(AB.allowsChange(inScope, foreign)).isTrue();
    }

    @Test
    void publicationsScopeToThemselvesAndPublicReaderDataIsNotPublicEditorialData() {
        var pub = new Publication(ID, "b", "Publication", 42, null, Set.of());
        var article = new Article(ID, "Article", null, "text", null);
        var tag = new Tag(ID, "Tag", null, null, null);
        assertThat(A.allows(pub)).isFalse();
        assertThat(AB.allows(pub)).isTrue();
        assertThat(AB.allows(article)).isFalse();
        assertThat(AB.allows(tag)).isFalse();
        assertThat(CHIEF.allows(article)).isTrue();
        assertThat(CHIEF.allows(tag)).isTrue();
    }

    private static EditorialScope.Grants grants(String... ids) {
        return new EditorialScope.Grants(false, Set.of(ids));
    }

    private static Spell spell(Set<String> products, DifficultyNumber dn, String text) {
        return new Spell(ID, "Spell", null, products, null, null, null, dn, null, null, text, null);
    }
}
