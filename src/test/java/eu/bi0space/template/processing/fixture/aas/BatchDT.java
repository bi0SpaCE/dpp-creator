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
package eu.bi0space.template.processing.fixture.aas;

import static java.util.Optional.ofNullable;

import de.fraunhofer.iosb.ilt.faaast.service.dataformat.EnvironmentSerializationManager;
import de.fraunhofer.iosb.ilt.faaast.service.dataformat.SerializationException;
import de.fraunhofer.iosb.ilt.faaast.service.model.serialization.DataFormat;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceBuilder;
import eu.bi0space.template.processing.Constants;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.eclipse.digitaltwin.aas4j.v3.model.AssetAdministrationShell;
import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.LangStringNameType;
import org.eclipse.digitaltwin.aas4j.v3.model.LangStringTextType;
import org.eclipse.digitaltwin.aas4j.v3.model.OperationVariable;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.aas4j.v3.model.Qualifiable;
import org.eclipse.digitaltwin.aas4j.v3.model.Qualifier;
import org.eclipse.digitaltwin.aas4j.v3.model.QualifierKind;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementCollection;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementList;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultAssetAdministrationShell;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultEnvironment;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultOperationVariable;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultProperty;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultQualifier;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodel;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementCollection;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementList;


public class BatchDT extends AasFixture {

    public static DefaultSubmodel.Builder batchDTTemplateBuilder() {
        return new DefaultSubmodel.Builder()
                .id(randomIdShort())
                .semanticId(Constants.SMT_BATCH_SEMANTIC_ID)
                .description(englishLangString("My test batch DT"))
                .submodelElements(emptyProperty(Constants.BATCH_START_ID_SHORT))
                .submodelElements(emptyProperty(Constants.BATCH_END_ID_SHORT))
                .submodelElements(emptyProperty(Constants.BATCH_OUTPUT_AMOUNT_ID_SHORT))
                .submodelElements(emptyProperty(Constants.BATCH_OUTPUT_UNIT_ID_SHORT))
                .submodelElements(emptyList(Constants.BATCH_USER_PROVIDED_PROPERTIES_ID_SHORT));
    }


    public static byte[] serialize(Submodel... toSerialize) throws SerializationException {
        return EnvironmentSerializationManager
                .serializerFor(DataFormat.AASX)
                .write(new DefaultEnvironment.Builder()
                        .assetAdministrationShells(holderFor(toSerialize))
                        .submodels(Arrays.stream(toSerialize).toList())
                        .build());
    }


    public static OperationVariable[] createBatchInputs(String batchId, Instant start, Instant end, Double amount, String unit) {
        return createBatchInputs(batchId, start, end, amount, unit,
                (SubmodelElementList) emptyList(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT));
    }


    public static OperationVariable[] createBatchInputs(String batchId, Instant start, Instant end, Double amount, String unit, SubmodelElementList userProvidedProperties) {
        return new OperationVariable[] {
                operationVariable(property(Constants.PROCESS_CREATE_BATCH_DT_BATCH_ID_ID_SHORT, batchId, DataTypeDefXsd.STRING)),
                operationVariable(property(Constants.PROCESS_CREATE_BATCH_DT_START_ID_SHORT, DateTimeFormatter.ISO_INSTANT.format(start), DataTypeDefXsd.DATE_TIME)),
                operationVariable(property(Constants.PROCESS_CREATE_BATCH_DT_END_ID_SHORT, DateTimeFormatter.ISO_INSTANT.format(end), DataTypeDefXsd.DATE_TIME)),
                operationVariable(property(Constants.PROCESS_CREATE_BATCH_DT_OUTPUT_AMOUNT_ID_SHORT, String.valueOf(amount), DataTypeDefXsd.DOUBLE)),
                operationVariable(property(Constants.PROCESS_CREATE_BATCH_DT_OUTPUT_UNIT_ID_SHORT, unit, DataTypeDefXsd.STRING)),
                operationVariable(userProvidedProperties)
        };
    }


    public static OperationVariable[] createBatchInoutputs() {
        return new OperationVariable[] {
                operationVariable(emptyList(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT))
        };
    }


    private static OperationVariable operationVariable(SubmodelElement submodelElement) {
        return new DefaultOperationVariable.Builder().value(submodelElement).build();
    }


    public static <T extends Qualifiable> T attachQualifier(T qualifiable, String type, String value) {
        List<Qualifier> qualifiers = ofNullable(qualifiable.getQualifiers()).orElse(new ArrayList<>());
        qualifiers.add(new DefaultQualifier.Builder()
                .semanticId(Constants.QUALIFIER_TEMPLATE_EXPRESSION_SEMANTIC_ID)
                .kind(QualifierKind.VALUE_QUALIFIER)
                .type(type)
                .value(value)
                .build());
        qualifiable.setQualifiers(qualifiers);

        return qualifiable;
    }


    public static Property userProvidedProperty(String idShort, DataTypeDefXsd valueType, String value, List<LangStringNameType> displayName,
                                                List<LangStringTextType> description) {
        DefaultProperty.Builder builder = new DefaultProperty.Builder()
                .idShort(idShort)
                .valueType(valueType)
                .value(value);
        ofNullable(displayName).ifPresent(builder::displayName);
        ofNullable(description).ifPresent(builder::description);

        return withUserProvidedQualifier(builder.build());
    }


    public static SubmodelElementCollection submodelElementCollection(String idShort, SubmodelElement... elements) {
        return new DefaultSubmodelElementCollection.Builder()
                .idShort(idShort)
                .value(List.of(elements))
                .build();
    }


    public static SubmodelElementList submodelElementList(String idShort, SubmodelElement... elements) {
        return new DefaultSubmodelElementList.Builder()
                .idShort(idShort)
                .value(List.of(elements))
                .build();
    }


    public static <T extends Qualifiable> T withUserProvidedQualifier(T qualifiable) {
        List<Qualifier> qualifiers = ofNullable(qualifiable.getQualifiers()).orElse(new ArrayList<>());
        qualifiers.add(new DefaultQualifier.Builder()
                .semanticId(Constants.QUALIFIER_TEMPLATE_USER_PROVIDED_SEMANTIC_ID)
                .kind(QualifierKind.VALUE_QUALIFIER)
                .type("value")
                .build());
        qualifiable.setQualifiers(qualifiers);

        return qualifiable;
    }


    public static SubmodelElementList userProvidedPropertyValues(String reference, String value) {
        return userProvidedPropertyValues(Map.of(reference, value));
    }


    public static SubmodelElementList userProvidedPropertyValues(Map<String, String> referenceToValue) {
        DefaultSubmodelElementList.Builder userProvidedProperties = new DefaultSubmodelElementList.Builder()
                .idShort(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT);
        referenceToValue.forEach((reference, value) -> userProvidedProperties
                .value(new DefaultSubmodelElementCollection.Builder()
                        .value(new DefaultProperty.Builder()
                                .idShort(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_REFERENCE_ID_SHORT)
                                .value(reference)
                                .valueType(DataTypeDefXsd.STRING)
                                .build())
                        .value(new DefaultProperty.Builder()
                                .idShort(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_VALUE_ID_SHORT)
                                .value(value)
                                .valueType(DataTypeDefXsd.STRING)
                                .build())
                        .build()));
        return userProvidedProperties.build();
    }


    public static AssetAdministrationShell holderFor(Submodel... submodel) {
        return new DefaultAssetAdministrationShell.Builder()
                .id(randomIdShort())
                .submodels(new ArrayList<>(Arrays.stream(submodel).toList().stream().map(ReferenceBuilder::forSubmodel).toList()))
                .build();
    }

}
