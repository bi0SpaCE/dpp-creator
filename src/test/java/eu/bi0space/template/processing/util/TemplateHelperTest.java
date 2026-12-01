/*
 * Copyright (c) 2024 Fraunhofer IOSB, eine rechtlich nicht selbstaendige
 * Einrichtung der Fraunhofer-Gesellschaft zur Foerderung der angewandten
 * Forschung e.V.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package eu.bi0space.template.processing.util;

import de.fraunhofer.iosb.ilt.faaast.service.util.DeepCopyHelper;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceBuilder;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceHelper;
import java.util.List;
import java.util.function.Consumer;
import org.eclipse.digitaltwin.aas4j.v3.model.AbstractLangString;
import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.Environment;
import org.eclipse.digitaltwin.aas4j.v3.model.LangStringTextType;
import org.eclipse.digitaltwin.aas4j.v3.model.ModellingKind;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.aas4j.v3.model.QualifierKind;
import org.eclipse.digitaltwin.aas4j.v3.model.Referable;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultConceptDescription;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultEnvironment;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultLangStringDefinitionTypeIec61360;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultLangStringNameType;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultLangStringPreferredNameTypeIec61360;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultLangStringShortNameTypeIec61360;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultLangStringTextType;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultProperty;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultQualifier;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodel;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementList;
import org.junit.Assert;
import org.junit.Test;


public class TemplateHelperTest {

    @Test
    public void testSetValuePropertyDescription() {
        Property property = new DefaultProperty.Builder()
                .description(new DefaultLangStringTextType.Builder().build())
                .build();
        // from String
        assertSetValue(
                property,
                "description[0]",
                "foo@en",
                x -> {
                    x.getDescription().getFirst().setText("foo");
                    x.getDescription().getFirst().setLanguage("en");
                });
        // from other implementations
        List<? extends AbstractLangString> differentLangStringTypes = List.of(
                new DefaultLangStringTextType.Builder()
                        .text("foo")
                        .language("en")
                        .build(),
                new DefaultLangStringNameType.Builder()
                        .text("foo")
                        .language("en")
                        .build(),
                new DefaultLangStringPreferredNameTypeIec61360.Builder()
                        .text("foo")
                        .language("en")
                        .build(),
                new DefaultLangStringShortNameTypeIec61360.Builder()
                        .text("foo")
                        .language("en")
                        .build(),
                new DefaultLangStringDefinitionTypeIec61360.Builder()
                        .text("foo")
                        .language("en")
                        .build());
        for (var langStringType: differentLangStringTypes) {
            assertSetValue(
                    property,
                    "description[0]",
                    langStringType,
                    x -> {
                        x.getDescription().getFirst().setText(langStringType.getText());
                        x.getDescription().getFirst().setLanguage(langStringType.getLanguage());
                    });
        }
        assertSetValue(
                property,
                "description",
                differentLangStringTypes,
                x -> x.setDescription(differentLangStringTypes.stream()
                        .map(y -> new DefaultLangStringTextType.Builder()
                                .text(y.getText())
                                .language(y.getLanguage())
                                .build())
                        .map(LangStringTextType.class::cast)
                        .toList()));
    }


    @Test
    public void testSetValueValueTypeFromString() {
        assertSetValue(
                new DefaultProperty.Builder()
                        .valueType(DataTypeDefXsd.DATE)
                        .build(),
                "valueType",
                "xs:double",
                x -> x.setValueType(DataTypeDefXsd.DOUBLE));
    }


    @Test
    public void testSetValueModellingKindFromString() {
        assertSetValue(
                new DefaultSubmodel.Builder()
                        .kind(ModellingKind.TEMPLATE)
                        .build(),
                "kind",
                "Instance",
                x -> x.setKind(ModellingKind.INSTANCE));
    }


    @Test
    public void testSetValueQualifierKindFromString() {
        assertSetValue(
                new DefaultSubmodel.Builder()
                        .qualifiers(new DefaultQualifier.Builder()
                                .kind(QualifierKind.VALUE_QUALIFIER)
                                .build())
                        .build(),
                "qualifiers[0].kind",
                "ConceptQualifier",
                x -> x.getQualifiers().getFirst().setKind(QualifierKind.CONCEPT_QUALIFIER));
    }


    @Test
    public void testSetValueSemanticIdFromString() {
        String value = "[ModelRef](Submodel)urn:aas:id:example:demo:submodel:1, (Property)foo";
        assertSetValue(
                new DefaultProperty.Builder().build(),
                "semanticId",
                value,
                x -> x.setSemanticId(ReferenceHelper.parse(value)));
    }


    @Test
    public void testSetValueSemanticIdFromConceptDescription() {
        DefaultConceptDescription value = new DefaultConceptDescription.Builder()
                .id("http://example.com/concept-description/1")
                .build();
        assertSetValue(
                new DefaultSubmodel.Builder().build(),
                "semanticId",
                value,
                new DefaultEnvironment.Builder()
                        .conceptDescriptions(value)
                        .build(),
                x -> x.setSemanticId(ReferenceBuilder.forConceptDescription("http://example.com/concept-description/1")));
    }


    @Test
    public void testSetValueSupplementalSemanticIdsFromStringList() {
        List<String> value = List.of(
                "[ModelRef](Submodel)urn:aas:id:example:demo:submodel:1, (Property)foo",
                "[ModelRef](Submodel)urn:aas:id:example:demo:submodel:1, (Property)foo");
        assertSetValue(
                new DefaultProperty.Builder().build(),
                "supplementalSemanticIds",
                value,
                x -> x.setSupplementalSemanticIds(value.stream().map(ReferenceHelper::parse).toList()));
    }


    @Test
    public void testSetValueListOrderRelevantFromString() {
        String value = "true";
        assertSetValue(
                new DefaultSubmodelElementList.Builder()
                        .orderRelevant(false)
                        .build(),
                "orderRelevant",
                value,
                x -> x.setOrderRelevant(true));
    }


    private static <T extends Referable> void assertSetValue(
                                                             T aasElement,
                                                             String attribute,
                                                             Object newValue,
                                                             Environment environment,
                                                             Consumer<T> modifyExpected) {
        T expected = DeepCopyHelper.deepCopy(aasElement);
        modifyExpected.accept(expected);
        T actual = DeepCopyHelper.deepCopy(aasElement);
        TemplateHelper.setValue(actual, attribute, newValue, environment);
        Assert.assertEquals(expected, actual);
    }


    private static <T extends Referable> void assertSetValue(
                                                             T aasElement,
                                                             String attribute,
                                                             Object newValue,
                                                             Consumer<T> modifyExpected) {
        assertSetValue(aasElement, attribute, newValue, null, modifyExpected);
    }
}
