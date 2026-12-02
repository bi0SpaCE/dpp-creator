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
package eu.bi0space.template.processing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.fraunhofer.iosb.ilt.faaast.service.ServiceContext;
import de.fraunhofer.iosb.ilt.faaast.service.assetconnection.AssetConnectionException;
import de.fraunhofer.iosb.ilt.faaast.service.config.CoreConfig;
import de.fraunhofer.iosb.ilt.faaast.service.dataformat.SerializationException;
import de.fraunhofer.iosb.ilt.faaast.service.exception.ConfigurationException;
import de.fraunhofer.iosb.ilt.faaast.service.exception.EndpointException;
import de.fraunhofer.iosb.ilt.faaast.service.model.api.modifier.QueryModifier;
import de.fraunhofer.iosb.ilt.faaast.service.model.api.paging.Page;
import de.fraunhofer.iosb.ilt.faaast.service.model.api.paging.PagingInfo;
import de.fraunhofer.iosb.ilt.faaast.service.model.exception.ResourceNotFoundException;
import de.fraunhofer.iosb.ilt.faaast.service.util.EncodingHelper;
import de.fraunhofer.iosb.ilt.faaast.service.util.EnvironmentHelper;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceBuilder;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceHelper;
import de.fraunhofer.iosb.ilt.faaast.service.util.StringHelper;
import eu.bi0space.dpp.creator.BatchSubmodelTemplateProcessor;
import eu.bi0space.dpp.creator.config.BatchTemplateProcessingConfig;
import eu.bi0space.template.processing.config.DCOFConfig;
import eu.bi0space.template.processing.config.DigitalTaggingConfig;
import eu.bi0space.template.processing.config.MFTConfig;
import eu.bi0space.template.processing.config.SCESConfig;
import eu.bi0space.template.processing.exception.MissingUserInputException;
import eu.bi0space.template.processing.exception.TemplateException;
import eu.bi0space.template.processing.fixture.aas.AasFixture;
import eu.bi0space.template.processing.fixture.aas.BatchDT;
import eu.bi0space.template.processing.fixture.aas.ProcessDT;
import eu.bi0space.template.processing.fixture.faaast.ServiceContextFixture;
import eu.bi0space.template.processing.fixture.faaast.persistence.PersistenceListener;
import eu.bi0space.template.processing.fixture.server.http.service.DCOFHttpServerFixture;
import eu.bi0space.template.processing.fixture.server.http.service.TimeSeriesElement;
import eu.bi0space.template.processing.helper.ExpressionHelper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.eclipse.digitaltwin.aas4j.v3.model.AssetAdministrationShell;
import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.KeyTypes;
import org.eclipse.digitaltwin.aas4j.v3.model.OperationVariable;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.aas4j.v3.model.Referable;
import org.eclipse.digitaltwin.aas4j.v3.model.Reference;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementCollection;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementList;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodel;
import org.junit.Rule;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


/**
 * Batch SMT Processor:
 * - Correctly retrieves data from process
 * - Correctly retrieves data from batch
 * - Correctly calls and retrieves data from process services
 * - Correctly stores DPP using given template (needs to have 1 AAS and N submodels)
 * - Correctly stores DPP at DPP repository (how to define DPP repository?) (use FA³ST Client to retrieve)
 */
public class BatchSubmodelTemplateProcessorTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(BatchSubmodelTemplateProcessorTest.class);

    private static final String SENSOR_ID = UUID.randomUUID().toString();
    private static final double SENSOR_MEASUREMENT = 42.0;
    private static final String TIME_SERIES_ID_SHORT = "TimeSeries";
    private static final String REPLACE_TARGET_ID_SHORT = "ToReplace";
    private static final String FIELD_ID_SHORT = "idShort";
    private static final String ADDITIONAL_SUBMODEL_ID = "changeme";
    private static final String ADDITIONAL_SUBMODEL_ID_EXPRESSION = "CONCAT('4', '2')";
    private static final String ADDITIONAL_SUBMODEL_EXPECTED_ID = "42";
    private static final int EXPECTED_REGISTERED_OPERATIONS = 2;
    private static final String DCOF_MQTT_ENDPOINT = "tcp://localhost:1883";
    private static final String DIGITAL_TAGGING_ENDPOINT = "http://localhost:5003";
    private static final String MATERIAL_FLOW_ENDPOINT = "http://localhost:5001";
    private static final String SCES_ENDPOINT = "http://localhost:5004";
    private static final String REQUIRED_USER_INPUT_OPERATOR_ID_SHORT = "Operator";
    private static final String REQUIRED_USER_INPUT_OPERATOR_NAME = "Batch operator";
    private static final String REQUIRED_USER_INPUT_OPERATOR_DESCRIPTION = "Operator responsible for this batch";
    private static final String REQUIRED_USER_INPUT_OPERATOR_VALUE = "Jane";
    private static final String REQUIRED_USER_INPUT_ENERGY_ID_SHORT = "EnergyConsumption";
    private static final String REQUIRED_USER_INPUT_ENERGY_VALUE = "42.0";
    private static final String OPTIONAL_USER_INPUT_PRODUCT_ID_SHORT = "Product";
    private static final String OPTIONAL_USER_INPUT_PRODUCT_VALUE = "Pizza dough";
    private static final String REQUIRED_USER_INPUT_STRING_DATATYPE = "xs:string";
    private static final String REQUIRED_USER_INPUT_DOUBLE_DATATYPE = "xs:double";
    private static final String REQUIRED_USER_INPUT_OPERATOR_NAME_DE = "Chargen-Betreuer";
    private static final String REQUIRED_USER_INPUT_OPERATOR_DESCRIPTION_DE = "Fuer diese Charge zustaendiger Betreiber";
    private static final String MALFORMED_REFERENCE = "no-valid-reference";
    private static final String NESTED_COLLECTION_ID_SHORT = "ProductionDetails";
    private static final String NESTED_LIST_ID_SHORT = "RecordedValues";
    private static final String NESTED_LIST_INDEX = "0";
    private static final String PREFERRED_LANGUAGE = "de";

    @Rule
    public final DCOFHttpServerFixture dcofHttp = new DCOFHttpServerFixture();

    /**
     * Verifies the complete templating mechanism: operation registration, the CreateBatchDT operation and the evaluation of
     * all template expressions.
     */
    @Test
    public void testTemplatingMechanismFull() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        List<TestUnit> tests = templatingTestCases();
        stubSensorData(batchStart, batchEnd);

        BatchTemplate batchTemplate = buildBatchTemplate(tests);
        ProcessingEnvironment environment = ProcessingEnvironment.start(batchTemplate.content(), processorConfig(dcofHttp.uri("/")));

        assertTrue(environment.registerProcessSubmodel());
        // registers the operations declared in ProcessSubmodelTemplateProcessor#getOperationImplementations()
        verify(environment.serviceContext(), times(EXPECTED_REGISTERED_OPERATIONS)).getAssetConnectionManager();
        assertTrue(environment.hasOperationProvider(Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT));

        OperationVariable[] operationResult = environment.invokeCreateBatch(
                UUID.randomUUID().toString(),
                batchStart,
                batchEnd,
                42.0,
                "potatoes");

        assertCreateBatchOperationResult(operationResult, batchTemplate.batchDTIdentifier());
        assertPersistedBatchEnvironment(environment);
        assertExpressionResults(environment.savedBatchDT(), tests);
        assertIdentifierExpression(environment.savedSubmodels());
    }


    /**
     * Verifies the CreateBatchDT operation workflow when the batch DT template contains required user-provided properties:
     * invoking the operation
     * fails and reports the missing properties via the UserProvidedProperties inoutput variable while no batch DT is
     * created; providing values for
     * the reported properties as operation input completes the operation and fills the values into the instantiated batch
     * DT.
     */
    @Test
    public void testOperationFailsUserInputRequired() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDTTemplate = batchTemplateWithRequiredUserInput();
        ProcessingEnvironment environment = ProcessingEnvironment.start(
                BatchDT.serialize(batchDTTemplate),
                processorConfig(dcofHttp.uri("/")));

        assertTrue(environment.registerProcessSubmodel());

        // invoking without any user input fails; the missing user-provided properties are reported via the inoutput variables
        OperationVariable[] inoutputs = BatchDT.createBatchInoutputs();
        AssetConnectionException exception = assertThrows(AssetConnectionException.class, () -> environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(UUID.randomUUID().toString(), batchStart, batchEnd, 42.0, "kg"),
                inoutputs));
        assertTrue(exception.getCause() instanceof MissingUserInputException);
        List<ReportedUserInput> reported = reportedUserInputs(inoutputs);
        assertEquals(2, reported.size());
        assertUserInputReported(reported, batchDTTemplate, REQUIRED_USER_INPUT_OPERATOR_ID_SHORT, REQUIRED_USER_INPUT_OPERATOR_NAME,
                REQUIRED_USER_INPUT_OPERATOR_DESCRIPTION, REQUIRED_USER_INPUT_STRING_DATATYPE);
        assertUserInputReported(reported, batchDTTemplate, REQUIRED_USER_INPUT_ENERGY_ID_SHORT, REQUIRED_USER_INPUT_ENERGY_ID_SHORT, "",
                REQUIRED_USER_INPUT_DOUBLE_DATATYPE);
        // the operation aborted; no batch DT was created
        assertTrue(environment.savedShells().isEmpty());
        assertTrue(environment.savedSubmodels().isEmpty());

        // providing a value for only one of the missing properties reports only the remaining one
        OperationVariable[] partiallyProvidedInoutputs = BatchDT.createBatchInoutputs();
        exception = assertThrows(AssetConnectionException.class, () -> environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(
                        UUID.randomUUID().toString(),
                        batchStart,
                        batchEnd,
                        42.0,
                        "kg",
                        BatchDT.userProvidedPropertyValues(
                                reportedUserInput(reported, batchDTTemplate, REQUIRED_USER_INPUT_OPERATOR_ID_SHORT).reference(),
                                REQUIRED_USER_INPUT_OPERATOR_VALUE)),
                partiallyProvidedInoutputs));
        assertTrue(exception.getCause() instanceof MissingUserInputException);
        List<ReportedUserInput> stillMissing = reportedUserInputs(partiallyProvidedInoutputs);
        assertEquals(1, stillMissing.size());
        assertUserInputReported(stillMissing, batchDTTemplate, REQUIRED_USER_INPUT_ENERGY_ID_SHORT, REQUIRED_USER_INPUT_ENERGY_ID_SHORT, "",
                REQUIRED_USER_INPUT_DOUBLE_DATATYPE);

        // providing values for all missing properties completes the operation
        OperationVariable[] operationResult = environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(
                        UUID.randomUUID().toString(),
                        batchStart,
                        batchEnd,
                        42.0,
                        "kg",
                        BatchDT.userProvidedPropertyValues(Map.of(
                                reportedUserInput(reported, batchDTTemplate, REQUIRED_USER_INPUT_OPERATOR_ID_SHORT).reference(),
                                REQUIRED_USER_INPUT_OPERATOR_VALUE,
                                reportedUserInput(reported, batchDTTemplate, REQUIRED_USER_INPUT_ENERGY_ID_SHORT).reference(),
                                REQUIRED_USER_INPUT_ENERGY_VALUE))),
                BatchDT.createBatchInoutputs());

        assertCreateBatchOperationResult(operationResult, batchDTTemplate.getId());
        assertEquals(1, environment.savedSubmodels().size());
        assertEquals(REQUIRED_USER_INPUT_OPERATOR_VALUE, batchDTPropertyValue(environment.savedBatchDT(), REQUIRED_USER_INPUT_OPERATOR_ID_SHORT));
        assertEquals(REQUIRED_USER_INPUT_ENERGY_VALUE, batchDTPropertyValue(environment.savedBatchDT(), REQUIRED_USER_INPUT_ENERGY_ID_SHORT));
        assertEquals(OPTIONAL_USER_INPUT_PRODUCT_VALUE, batchDTPropertyValue(environment.savedBatchDT(), OPTIONAL_USER_INPUT_PRODUCT_ID_SHORT));
    }


    /**
     * Verifies that providing a value for a template property that is not marked user-provided fails the CreateBatchDT
     * operation without persisting
     * anything.
     */
    @Test
    public void testUserInputForPropertyNotMarkedUserProvided() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDTTemplate = BatchDT.batchDTTemplateBuilder().build();
        ProcessingEnvironment environment = ProcessingEnvironment.start(
                BatchDT.serialize(batchDTTemplate),
                processorConfig(dcofHttp.uri("/")));

        assertTrue(environment.registerProcessSubmodel());

        // the Start property exists in the template but is not marked user-provided
        AssetConnectionException exception = assertThrows(AssetConnectionException.class, () -> environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(
                        UUID.randomUUID().toString(),
                        batchStart,
                        batchEnd,
                        42.0,
                        "kg",
                        BatchDT.userProvidedPropertyValues(
                                ReferenceHelper.asString(propertyReference(batchDTTemplate, Constants.BATCH_START_ID_SHORT)),
                                DateTimeFormatter.ISO_INSTANT.format(Instant.EPOCH))),
                BatchDT.createBatchInoutputs()));
        assertTrue(exception.getCause() instanceof TemplateException);
        // the rejected property is the one the input addressed (the processor already set the batch metadata on it)
        assertTrue(exception.getCause().getMessage().contains("user-provided property not found"));
        assertTrue(exception.getCause().getMessage().contains(Constants.BATCH_START_ID_SHORT));
        // the operation aborted; no batch DT was created
        assertTrue(environment.savedShells().isEmpty());
        assertTrue(environment.savedSubmodels().isEmpty());
    }


    /**
     * Verifies that user input whose reference does not resolve anywhere in the template is silently ignored by the
     * resolver while the operation
     * still reports the remaining missing properties. Documents the current silent-drop semantics.
     */
    @Test
    public void testUserInputUnresolvableReferenceIgnored() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDTTemplate = batchTemplateWithRequiredUserInput();
        ProcessingEnvironment environment = ProcessingEnvironment.start(
                BatchDT.serialize(batchDTTemplate),
                processorConfig(dcofHttp.uri("/")));

        assertTrue(environment.registerProcessSubmodel());

        // the Operator property is provided; the second input references a property that exists nowhere in the template
        String unresolvableReference = ReferenceHelper.asString(new ReferenceBuilder()
                .submodel(batchDTTemplate)
                .element("ThisPropertyDoesNotExistAnywhere", KeyTypes.PROPERTY)
                .build());
        OperationVariable[] inoutputs = BatchDT.createBatchInoutputs();
        AssetConnectionException exception = assertThrows(AssetConnectionException.class, () -> environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(
                        UUID.randomUUID().toString(),
                        batchStart,
                        batchEnd,
                        42.0,
                        "kg",
                        BatchDT.userProvidedPropertyValues(Map.of(
                                ReferenceHelper.asString(propertyReference(batchDTTemplate, REQUIRED_USER_INPUT_OPERATOR_ID_SHORT)),
                                REQUIRED_USER_INPUT_OPERATOR_VALUE,
                                unresolvableReference,
                                REQUIRED_USER_INPUT_ENERGY_VALUE))),
                inoutputs));
        // the unresolvable input was dropped; only the still-missing EnergyConsumption property is reported
        assertTrue(exception.getCause() instanceof MissingUserInputException);
        List<ReportedUserInput> reported = reportedUserInputs(inoutputs);
        assertEquals(1, reported.size());
        assertUserInputReported(reported, batchDTTemplate, REQUIRED_USER_INPUT_ENERGY_ID_SHORT, REQUIRED_USER_INPUT_ENERGY_ID_SHORT, "",
                REQUIRED_USER_INPUT_DOUBLE_DATATYPE);
        // the operation aborted; no batch DT was created
        assertTrue(environment.savedShells().isEmpty());
        assertTrue(environment.savedSubmodels().isEmpty());

        // completing the operation with the unresolvable input still present succeeds as well
        OperationVariable[] operationResult = environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(
                        UUID.randomUUID().toString(),
                        batchStart,
                        batchEnd,
                        42.0,
                        "kg",
                        BatchDT.userProvidedPropertyValues(Map.of(
                                ReferenceHelper.asString(propertyReference(batchDTTemplate, REQUIRED_USER_INPUT_OPERATOR_ID_SHORT)),
                                REQUIRED_USER_INPUT_OPERATOR_VALUE,
                                ReferenceHelper.asString(propertyReference(batchDTTemplate, REQUIRED_USER_INPUT_ENERGY_ID_SHORT)),
                                REQUIRED_USER_INPUT_ENERGY_VALUE,
                                unresolvableReference,
                                REQUIRED_USER_INPUT_OPERATOR_VALUE))),
                BatchDT.createBatchInoutputs());

        assertCreateBatchOperationResult(operationResult, batchDTTemplate.getId());
        assertEquals(1, environment.savedSubmodels().size());
        assertEquals(REQUIRED_USER_INPUT_OPERATOR_VALUE, batchDTPropertyValue(environment.savedBatchDT(), REQUIRED_USER_INPUT_OPERATOR_ID_SHORT));
        assertEquals(REQUIRED_USER_INPUT_ENERGY_VALUE, batchDTPropertyValue(environment.savedBatchDT(), REQUIRED_USER_INPUT_ENERGY_ID_SHORT));
    }


    /**
     * Verifies that a blank value for a missing user-provided property counts as provided: the operation succeeds and the
     * blank value ends up in the
     * instantiated batch DT. Pins down the surprising semantics.
     */
    @Test
    public void testUserInputBlankValueCountsAsProvided() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDTTemplate = batchTemplateWithRequiredUserInput();
        ProcessingEnvironment environment = ProcessingEnvironment.start(
                BatchDT.serialize(batchDTTemplate),
                processorConfig(dcofHttp.uri("/")));

        assertTrue(environment.registerProcessSubmodel());

        // a blank value for the Operator property makes it count as provided
        OperationVariable[] operationResult = environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(
                        UUID.randomUUID().toString(),
                        batchStart,
                        batchEnd,
                        42.0,
                        "kg",
                        BatchDT.userProvidedPropertyValues(Map.of(
                                ReferenceHelper.asString(propertyReference(batchDTTemplate, REQUIRED_USER_INPUT_OPERATOR_ID_SHORT)),
                                "",
                                ReferenceHelper.asString(propertyReference(batchDTTemplate, REQUIRED_USER_INPUT_ENERGY_ID_SHORT)),
                                REQUIRED_USER_INPUT_ENERGY_VALUE))),
                BatchDT.createBatchInoutputs());

        assertCreateBatchOperationResult(operationResult, batchDTTemplate.getId());
        assertEquals(1, environment.savedSubmodels().size());
        // the blank value was carried into the batch DT as-is
        assertEquals("", batchDTPropertyValue(environment.savedBatchDT(), REQUIRED_USER_INPUT_OPERATOR_ID_SHORT));
        assertEquals(REQUIRED_USER_INPUT_ENERGY_VALUE, batchDTPropertyValue(environment.savedBatchDT(), REQUIRED_USER_INPUT_ENERGY_ID_SHORT));
        assertEquals(OPTIONAL_USER_INPUT_PRODUCT_VALUE, batchDTPropertyValue(environment.savedBatchDT(), OPTIONAL_USER_INPUT_PRODUCT_ID_SHORT));
    }


    /**
     * Verifies that user-provided properties nested inside a collection and inside a list of the batch DT template are
     * reported with their full
     * reference (including the list index) and that provided values are round-tripped into the corresponding nested
     * elements of the instantiated
     * batch DT.
     */
    @Test
    public void testUserInputNestedUserProvidedProperty() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDTTemplate = BatchDT.batchDTTemplateBuilder()
                .submodelElements(BatchDT.submodelElementCollection(
                        NESTED_COLLECTION_ID_SHORT,
                        BatchDT.userProvidedProperty(REQUIRED_USER_INPUT_OPERATOR_ID_SHORT, DataTypeDefXsd.STRING, null, null, null)))
                .submodelElements(BatchDT.submodelElementList(
                        NESTED_LIST_ID_SHORT,
                        BatchDT.userProvidedProperty(REQUIRED_USER_INPUT_ENERGY_ID_SHORT, DataTypeDefXsd.DOUBLE, null, null, null)))
                .build();
        ProcessingEnvironment environment = ProcessingEnvironment.start(
                BatchDT.serialize(batchDTTemplate),
                processorConfig(dcofHttp.uri("/")));

        assertTrue(environment.registerProcessSubmodel());

        Reference operatorReference = new ReferenceBuilder()
                .submodel(batchDTTemplate)
                .element(NESTED_COLLECTION_ID_SHORT, KeyTypes.SUBMODEL_ELEMENT_COLLECTION)
                .element(REQUIRED_USER_INPUT_OPERATOR_ID_SHORT, KeyTypes.PROPERTY)
                .build();
        // references to elements of a list use the index instead of the idShort
        Reference energyReference = new ReferenceBuilder()
                .submodel(batchDTTemplate)
                .element(NESTED_LIST_ID_SHORT, KeyTypes.SUBMODEL_ELEMENT_LIST)
                .element(NESTED_LIST_INDEX, KeyTypes.PROPERTY)
                .build();

        // both nested properties are reported as missing
        OperationVariable[] inoutputs = BatchDT.createBatchInoutputs();
        AssetConnectionException exception = assertThrows(AssetConnectionException.class, () -> environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(UUID.randomUUID().toString(), batchStart, batchEnd, 42.0, "kg"),
                inoutputs));
        assertTrue(exception.getCause() instanceof MissingUserInputException);
        List<ReportedUserInput> reported = reportedUserInputs(inoutputs);
        assertEquals(2, reported.size());
        ReportedUserInput reportedOperatorInput = reportedUserInput(reported, operatorReference, REQUIRED_USER_INPUT_OPERATOR_ID_SHORT);
        ReportedUserInput reportedEnergyInput = reportedUserInput(reported, energyReference, REQUIRED_USER_INPUT_ENERGY_ID_SHORT);
        assertEquals(REQUIRED_USER_INPUT_STRING_DATATYPE, reportedOperatorInput.datatype());
        assertEquals(REQUIRED_USER_INPUT_DOUBLE_DATATYPE, reportedEnergyInput.datatype());

        // providing values for the nested properties via the reported references completes the operation
        OperationVariable[] operationResult = environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(
                        UUID.randomUUID().toString(),
                        batchStart,
                        batchEnd,
                        42.0,
                        "kg",
                        BatchDT.userProvidedPropertyValues(Map.of(
                                reportedOperatorInput.reference(),
                                REQUIRED_USER_INPUT_OPERATOR_VALUE,
                                reportedEnergyInput.reference(),
                                REQUIRED_USER_INPUT_ENERGY_VALUE))),
                BatchDT.createBatchInoutputs());

        assertCreateBatchOperationResult(operationResult, batchDTTemplate.getId());
        assertEquals(1, environment.savedSubmodels().size());
        // the values were filled into the nested elements of the instantiated batch DT
        assertEquals(REQUIRED_USER_INPUT_OPERATOR_VALUE,
                batchDTPropertyValue(environment.savedBatchDT(), ReferenceHelper.parse(reportedOperatorInput.reference())));
        assertEquals(REQUIRED_USER_INPUT_ENERGY_VALUE,
                batchDTPropertyValue(environment.savedBatchDT(), ReferenceHelper.parse(reportedEnergyInput.reference())));
    }


    /**
     * Verifies that a user-provided property inside a non-batch template submodel is found and reported with a reference
     * into that submodel, and that
     * a provided value is persisted into the instantiated submodel.
     */
    @Test
    public void testUserInputInNonBatchTemplateSubmodel() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDTTemplate = BatchDT.batchDTTemplateBuilder().build();
        ProcessingEnvironment environment = ProcessingEnvironment.start(
                BatchDT.serialize(batchDTTemplate, submodelWithUserProvidedProperty()),
                processorConfig(dcofHttp.uri("/")));

        assertTrue(environment.registerProcessSubmodel());

        // the report contains the property from the additional submodel
        OperationVariable[] inoutputs = BatchDT.createBatchInoutputs();
        AssetConnectionException exception = assertThrows(AssetConnectionException.class, () -> environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(UUID.randomUUID().toString(), batchStart, batchEnd, 42.0, "kg"),
                inoutputs));
        assertTrue(exception.getCause() instanceof MissingUserInputException);
        List<ReportedUserInput> reported = reportedUserInputs(inoutputs);
        assertEquals(1, reported.size());
        ReportedUserInput reportedOperatorInput = reported.getFirst();
        assertEquals(REQUIRED_USER_INPUT_OPERATOR_NAME, reportedOperatorInput.name());
        assertEquals(REQUIRED_USER_INPUT_OPERATOR_DESCRIPTION, reportedOperatorInput.description());
        assertEquals(REQUIRED_USER_INPUT_STRING_DATATYPE, reportedOperatorInput.datatype());
        assertTrue(StringHelper.isBlank(reportedOperatorInput.value()));
        // the reference points into the additional submodel, not into the batch submodel
        Reference reportedReference = ReferenceHelper.parse(reportedOperatorInput.reference());
        assertEquals(2, reportedReference.getKeys().size());
        assertEquals(KeyTypes.SUBMODEL, reportedReference.getKeys().getFirst().getType());
        assertEquals(ADDITIONAL_SUBMODEL_ID, reportedReference.getKeys().getFirst().getValue());
        assertEquals(KeyTypes.PROPERTY, reportedReference.getKeys().getLast().getType());
        assertEquals(REQUIRED_USER_INPUT_OPERATOR_ID_SHORT, reportedReference.getKeys().getLast().getValue());

        // providing the value completes the operation
        OperationVariable[] operationResult = environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(
                        UUID.randomUUID().toString(),
                        batchStart,
                        batchEnd,
                        42.0,
                        "kg",
                        BatchDT.userProvidedPropertyValues(reportedOperatorInput.reference(), REQUIRED_USER_INPUT_OPERATOR_VALUE)),
                BatchDT.createBatchInoutputs());

        assertCreateBatchOperationResult(operationResult, batchDTTemplate.getId());
        assertPersistedBatchEnvironment(environment);
        // the value was persisted in the instantiated additional submodel whose id expression was evaluated
        Submodel instantiatedAdditionalSubmodel = environment.savedSubmodels().stream()
                .filter(submodel -> Objects.isNull(submodel.getSemanticId()))
                .findFirst()
                .orElseThrow();
        assertEquals(ADDITIONAL_SUBMODEL_EXPECTED_ID, instantiatedAdditionalSubmodel.getId());
        assertEquals(REQUIRED_USER_INPUT_OPERATOR_VALUE,
                batchDTPropertyValue(instantiatedAdditionalSubmodel, REQUIRED_USER_INPUT_OPERATOR_ID_SHORT));
    }


    /**
     * Verifies that user input with a malformed reference string fails the operation with a meaningful parse error.
     */
    @Test
    public void testUserInputMalformedReference() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDTTemplate = batchTemplateWithRequiredUserInput();
        ProcessingEnvironment environment = ProcessingEnvironment.start(
                BatchDT.serialize(batchDTTemplate),
                processorConfig(dcofHttp.uri("/")));

        assertTrue(environment.registerProcessSubmodel());

        OperationVariable[] inoutputs = BatchDT.createBatchInoutputs();
        AssetConnectionException exception = assertThrows(AssetConnectionException.class, () -> environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(
                        UUID.randomUUID().toString(),
                        batchStart,
                        batchEnd,
                        42.0,
                        "kg",
                        BatchDT.userProvidedPropertyValues(MALFORMED_REFERENCE, REQUIRED_USER_INPUT_OPERATOR_VALUE)),
                inoutputs));
        // ReferenceHelper#parse rejects the input before any template processing happens
        assertTrue(exception.getCause() instanceof IllegalArgumentException);
        assertEquals("key is missing type information", exception.getCause().getMessage());
        // the operation aborted; no batch DT was created
        assertTrue(environment.savedShells().isEmpty());
        assertTrue(environment.savedSubmodels().isEmpty());
    }


    /**
     * Verifies that the missing-user-input report uses the configured preferred language when picking the displayName and
     * description of multilingual
     * user-provided properties.
     */
    @Test
    public void testUserInputPreferredLanguage() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDTTemplate = BatchDT.batchDTTemplateBuilder()
                .submodelElements(BatchDT.userProvidedProperty(
                        REQUIRED_USER_INPUT_OPERATOR_ID_SHORT,
                        DataTypeDefXsd.STRING,
                        null,
                        List.of(
                                AasFixture.name("en", REQUIRED_USER_INPUT_OPERATOR_NAME),
                                AasFixture.name(PREFERRED_LANGUAGE, REQUIRED_USER_INPUT_OPERATOR_NAME_DE)),
                        List.of(
                                AasFixture.langString("en", REQUIRED_USER_INPUT_OPERATOR_DESCRIPTION),
                                AasFixture.langString(PREFERRED_LANGUAGE, REQUIRED_USER_INPUT_OPERATOR_DESCRIPTION_DE))))
                .build();
        ProcessingEnvironment environment = ProcessingEnvironment.start(
                BatchDT.serialize(batchDTTemplate),
                processorConfig(dcofHttp.uri("/"), PREFERRED_LANGUAGE));

        assertTrue(environment.registerProcessSubmodel());

        OperationVariable[] inoutputs = BatchDT.createBatchInoutputs();
        AssetConnectionException exception = assertThrows(AssetConnectionException.class, () -> environment.invoke(
                Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                BatchDT.createBatchInputs(UUID.randomUUID().toString(), batchStart, batchEnd, 42.0, "kg"),
                inoutputs));
        assertTrue(exception.getCause() instanceof MissingUserInputException);
        List<ReportedUserInput> reported = reportedUserInputs(inoutputs);
        assertEquals(1, reported.size());
        ReportedUserInput reportedOperatorInput = reported.getFirst();
        // English is the first language in the lists, but the report uses the configured preferred language
        assertEquals(REQUIRED_USER_INPUT_OPERATOR_NAME_DE, reportedOperatorInput.name());
        assertEquals(REQUIRED_USER_INPUT_OPERATOR_DESCRIPTION_DE, reportedOperatorInput.description());
        assertEquals(REQUIRED_USER_INPUT_STRING_DATATYPE, reportedOperatorInput.datatype());
        assertTrue(StringHelper.isBlank(reportedOperatorInput.value()));
    }


    @Test
    public void testFixture() throws Exception {
        String start = toIso(Instant.now().minus(4, ChronoUnit.HOURS));
        String end = toIso(Instant.now().plus(4, ChronoUnit.HOURS));
        List<TimeSeriesElement> measurements = List.of(new TimeSeriesElement(Instant.now(), SENSOR_MEASUREMENT));
        dcofHttp.doReturnSensorData(SENSOR_ID, start, end, measurements);

        try (HttpClient client = HttpClient.newHttpClient()) {
            assertMeasurementsResponse(client, start, end, measurements);
            assertHealthResponse(client);
        }
    }


    private void stubSensorData(Instant start, Instant end) throws JsonProcessingException {
        List<TimeSeriesElement> measurements = List.of(new TimeSeriesElement(Instant.now(), SENSOR_MEASUREMENT));
        dcofHttp.doReturnSensorData(SENSOR_ID, toIso(start), toIso(end), measurements);
    }


    private static List<TestUnit> templatingTestCases() {
        return List.of(
                TestUnit.property("41.0 + 1", "42.0", "value", ref -> ((Property) ref).getValue()),
                TestUnit.property("42.0", "42.0", "value", ref -> ((Property) ref).getValue()),
                TestUnit.property("false", "false", "value", ref -> ((Property) ref).getValue()),
                TestUnit.renamingProperty("'fourtytwo'", "fourtytwo"),
                TestUnit.renamingProperty("CONCAT('fourtytwo','-','hello')", "fourtytwo-hello"),
                TestUnit.submodelElementList(
                        ExpressionHelper.serviceCall(Constants.SERVICE_SENSOR_ID_SHORT, Map.of("id", SENSOR_ID)),
                        Double.toString(SENSOR_MEASUREMENT),
                        Constants.THIS,
                        BatchSubmodelTemplateProcessorTest::lastTimeSeriesValue,
                        TIME_SERIES_ID_SHORT),
                TestUnit.property(String.format("MAX(%s)", ExpressionHelper.serviceCall(Constants.SERVICE_SENSOR_ID_SHORT, Map.of("id", SENSOR_ID))), "42.0", "value",
                        x -> ((Property) x).getValue()),
                TestUnit.property(
                        ExpressionHelper.reference("this", List.of(Constants.BATCH_START_ID_SHORT)),
                        submodel -> submodel.getSubmodelElements().stream()
                                .filter(sme -> Objects.equals(sme.getIdShort(), REPLACE_TARGET_ID_SHORT))
                                .findFirst()
                                .orElseThrow(),
                        Constants.THIS,
                        x -> x,
                        REPLACE_TARGET_ID_SHORT));
    }


    private static Object lastTimeSeriesValue(Referable timeSeries) {
        var measurement = (SubmodelElementCollection) ((SubmodelElementList) timeSeries).getValue().getFirst();
        return ((Property) measurement.getValue().getLast()).getValue();
    }


    private static BatchTemplate buildBatchTemplate(List<TestUnit> tests) throws SerializationException {
        DefaultSubmodel.Builder batchDTTemplateBuilder = BatchDT.batchDTTemplateBuilder();
        tests.forEach(test -> batchDTTemplateBuilder.submodelElements(test.submodelElement()));
        Submodel batchDTTemplate = batchDTTemplateBuilder.build();
        return new BatchTemplate(
                batchDTTemplate.getId(),
                BatchDT.serialize(batchDTTemplate, submodelWithIdentifierExpression()));
    }


    private static Submodel submodelWithIdentifierExpression() {
        return BatchDT.attachQualifier(
                new DefaultSubmodel.Builder().id(ADDITIONAL_SUBMODEL_ID).build(),
                Constants.FIELD_IDENTIFIABLE_ID,
                ADDITIONAL_SUBMODEL_ID_EXPRESSION);
    }


    private static Submodel submodelWithUserProvidedProperty() {
        return BatchDT.attachQualifier(
                new DefaultSubmodel.Builder()
                        .id(ADDITIONAL_SUBMODEL_ID)
                        .submodelElements(BatchDT.userProvidedProperty(
                                REQUIRED_USER_INPUT_OPERATOR_ID_SHORT,
                                DataTypeDefXsd.STRING,
                                null,
                                List.of(AasFixture.name("en", REQUIRED_USER_INPUT_OPERATOR_NAME)),
                                List.of(AasFixture.langString("en", REQUIRED_USER_INPUT_OPERATOR_DESCRIPTION))))
                        .build(),
                Constants.FIELD_IDENTIFIABLE_ID,
                ADDITIONAL_SUBMODEL_ID_EXPRESSION);
    }


    private static BatchTemplateProcessingConfig processorConfig(URI dcofEndpoint) {
        return processorConfig(dcofEndpoint, null);
    }


    private static BatchTemplateProcessingConfig processorConfig(URI dcofEndpoint, String preferredLanguage) {
        return BatchTemplateProcessingConfig.builder()
                .dataCollectionConfig(DCOFConfig.builder()
                        .restEndpoint(dcofEndpoint.toString())
                        .mqttEndpoint(DCOF_MQTT_ENDPOINT)
                        .build())
                .digitalTaggingConfig(DigitalTaggingConfig.builder().endpoint(DIGITAL_TAGGING_ENDPOINT).build())
                .materialFlowConfig(MFTConfig.builder().endpoint(MATERIAL_FLOW_ENDPOINT).build())
                .scesConfig(SCESConfig.builder().endpoint(SCES_ENDPOINT).build())
                .preferredLanguage(preferredLanguage)
                .build();
    }


    private static void assertCreateBatchOperationResult(OperationVariable[] operationResult, String expectedBatchDTIdentifier) {
        assertEquals(1, operationResult.length);

        Property batchEndpoint = (Property) operationResult[0].getValue();
        assertEquals(Constants.PROCESS_CREATE_BATCH_DT_BATCH_ENDPOINT_ID_SHORT, batchEndpoint.getIdShort());
        assertEquals(expectedBatchDTIdentifier,
                EncodingHelper.base64UrlDecode(Arrays.stream(batchEndpoint.getValue().split("/")).toList().getLast()));
    }


    private static void assertPersistedBatchEnvironment(ProcessingEnvironment environment) {
        // one AAS for the batch DT environment and one for the process DT the batch DT is attached to
        assertEquals(2, environment.savedShells().size());
        assertEquals(2, environment.savedShells().getFirst().getSubmodels().size());
        assertEquals(2, environment.savedSubmodels().size());
    }


    private static void assertExpressionResults(Submodel batchDT, List<TestUnit> tests) {
        tests.forEach(test -> assertExpressionResult(batchDT, test));
    }


    private static void assertExpressionResult(Submodel batchDT, TestUnit test) {
        Object expectedResult = test.expectedResultAccessor().apply(batchDT);
        LOGGER.info("evaluating {}. should be: {}", test.expression(), expectedResult);
        assertEquals(expectedResult, batchDT.getSubmodelElements().stream()
                .filter(elem -> Objects.equals(elem.getIdShort(), test.resultIdShort()))
                .map(test.targetAccessor())
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException(String.format(
                        "No result present (idShort: %s, expression: %s, expectedResult: %s)",
                        test.resultIdShort(),
                        test.expression(),
                        expectedResult))));
    }


    private static void assertIdentifierExpression(List<Submodel> persistedSubmodels) {
        Submodel additionalSubmodel = persistedSubmodels.stream()
                .filter(submodel -> Objects.isNull(submodel.getSemanticId()))
                .findFirst()
                .orElseThrow();
        assertEquals(ADDITIONAL_SUBMODEL_EXPECTED_ID, additionalSubmodel.getId());
    }


    private static Submodel batchTemplateWithRequiredUserInput() {
        return BatchDT.batchDTTemplateBuilder()
                .submodelElements(BatchDT.userProvidedProperty(
                        REQUIRED_USER_INPUT_OPERATOR_ID_SHORT,
                        DataTypeDefXsd.STRING,
                        null,
                        List.of(AasFixture.name("en", REQUIRED_USER_INPUT_OPERATOR_NAME)),
                        List.of(AasFixture.langString("en", REQUIRED_USER_INPUT_OPERATOR_DESCRIPTION))))
                .submodelElements(BatchDT.userProvidedProperty(REQUIRED_USER_INPUT_ENERGY_ID_SHORT, DataTypeDefXsd.DOUBLE, null, null, null))
                .submodelElements(BatchDT.userProvidedProperty(
                        OPTIONAL_USER_INPUT_PRODUCT_ID_SHORT,
                        DataTypeDefXsd.STRING,
                        OPTIONAL_USER_INPUT_PRODUCT_VALUE,
                        null,
                        null))
                .build();
    }


    /**
     * A required user-provided property as reported by the CreateBatchDT operation via the UserProvidedProperties inoutput
     * variable.
     */
    private record ReportedUserInput(String reference, String name, String description, String datatype, String value) {}


    private static List<ReportedUserInput> reportedUserInputs(OperationVariable[] inoutputs) {
        SubmodelElementList userProvidedProperties = (SubmodelElementList) Arrays.stream(inoutputs)
                .map(OperationVariable::getValue)
                .filter(x -> Objects.equals(x.getIdShort(), Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("no UserProvidedProperties inoutput variable present"));
        return userProvidedProperties.getValue().stream()
                .map(SubmodelElementCollection.class::cast)
                .map(x -> new ReportedUserInput(
                        reportedPropertyValue(x, Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_REFERENCE_ID_SHORT),
                        reportedPropertyValue(x, Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_NAME_ID_SHORT),
                        reportedPropertyValue(x, Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_DESCRIPTION_ID_SHORT),
                        reportedPropertyValue(x, Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_DATATYPE_ID_SHORT),
                        reportedPropertyValue(x, Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_VALUE_ID_SHORT)))
                .toList();
    }


    private static Reference propertyReference(Submodel batchDTTemplate, String propertyIdShort) {
        return new ReferenceBuilder()
                .submodel(batchDTTemplate)
                .element(propertyIdShort, KeyTypes.PROPERTY)
                .build();
    }


    private static ReportedUserInput reportedUserInput(List<ReportedUserInput> reported, Submodel batchDTTemplate, String propertyIdShort) {
        return reportedUserInput(reported, propertyReference(batchDTTemplate, propertyIdShort), propertyIdShort);
    }


    private static ReportedUserInput reportedUserInput(List<ReportedUserInput> reported, Reference expectedReference, String propertyIdShort) {
        return reported.stream()
                .filter(x -> ReferenceHelper.equals(expectedReference, ReferenceHelper.parse(x.reference())))
                .findFirst()
                .orElseThrow(() -> new AssertionError(String.format(
                        "property '%s' not reported as missing user input (expected reference: %s, reported: %s)",
                        propertyIdShort,
                        ReferenceHelper.asString(expectedReference),
                        reported.stream().map(ReportedUserInput::reference).toList())));
    }


    private static void assertUserInputReported(List<ReportedUserInput> reported, Submodel batchDTTemplate, String propertyIdShort, String expectedName,
                                                String expectedDescription, String expectedDatatype) {
        ReportedUserInput actual = reportedUserInput(reported, batchDTTemplate, propertyIdShort);
        assertEquals(expectedName, actual.name());
        assertEquals(expectedDescription, actual.description());
        assertEquals(expectedDatatype, actual.datatype());
        // no value could be reported for the missing property
        assertTrue(StringHelper.isBlank(actual.value()));
    }


    private static String reportedPropertyValue(SubmodelElementCollection collection, String propertyIdShort) {
        return propertyIn(collection, propertyIdShort).getValue();
    }


    private static Property propertyIn(SubmodelElementCollection collection, String propertyIdShort) {
        return collection.getValue().stream()
                .filter(x -> Objects.equals(x.getIdShort(), propertyIdShort))
                .map(Property.class::cast)
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException(String.format("no property '%s' present", propertyIdShort)));
    }


    private static String batchDTPropertyValue(Submodel batchDT, String propertyIdShort) {
        return batchDT.getSubmodelElements().stream()
                .filter(x -> Objects.equals(x.getIdShort(), propertyIdShort))
                .map(Property.class::cast)
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException(String.format("no property '%s' present in batch DT", propertyIdShort)))
                .getValue();
    }


    private static String batchDTPropertyValue(Submodel batchDT, Reference reference) throws ResourceNotFoundException {
        return EnvironmentHelper.resolve(reference, batchDT, Property.class).getValue();
    }


    private void assertMeasurementsResponse(HttpClient client, String start, String end, List<TimeSeriesElement> measurements)
            throws IOException, InterruptedException {
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder(dcofHttp.uri(String.format("/measurements?sensor=%s&start=%s&end=%s",
                        EncodingHelper.urlEncode(SENSOR_ID), start, end)))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertEquals(new ObjectMapper().writeValueAsString(measurements), response.body());
    }


    private void assertHealthResponse(HttpClient client) throws IOException, InterruptedException {
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder(dcofHttp.uri("/health"))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertEquals("{\"status\":\"ok\"}", response.body());
    }


    private static String toIso(Instant instant) {
        return DateTimeFormatter.ISO_INSTANT.format(instant);
    }


    /**
     * The batch DT template under test together with the identifier of the batch DT submodel it contains.
     */
    private record BatchTemplate(String batchDTIdentifier, byte[] content) {}


    /**
     * A submodel element with an attached template expression together with the expectation for the corresponding element in the instantiated batch
     * DT.
     */
    record TestUnit(SubmodelElement submodelElement, String expression, Function<Submodel, Object> expectedResultAccessor, String targetField,
            Function<Referable, Object> targetAccessor,
            String resultIdShort) {

        /**
         * A property whose idShort is set by the expression, i.e. the element gets renamed when instantiating the batch DT.
         */
        public static TestUnit renamingProperty(String expression, String resultIdShort) {
            return new TestUnit(
                    ExpressionHelper.expression(AasFixture.randomIdShort(), FIELD_ID_SHORT, expression),
                    expression,
                    submodel -> resultIdShort,
                    FIELD_ID_SHORT,
                    Referable::getIdShort,
                    resultIdShort);
        }

        public static TestUnit submodelElementList(String expression, Function<Submodel, Object> expectedResultAccessor, String targetField,
                Function<Referable, Object> targetAccessor,
                String idShort) {
            return new TestUnit(ExpressionHelper.expressionAsList(idShort, targetField, expression), expression, expectedResultAccessor, targetField, targetAccessor, idShort);
        }

        public static TestUnit submodelElementList(String expression, String expectedResult, String targetField,
                Function<Referable, Object> targetAccessor,
                String idShort) {
            return new TestUnit(ExpressionHelper.expressionAsList(idShort, targetField, expression), expression, submodel -> expectedResult, targetField, targetAccessor, idShort);
        }

        public static TestUnit property(String expression, String expectedResult, String targetField, Function<Referable, Object> targetAccessor) {
            return property(expression, (submodel -> expectedResult), targetField, targetAccessor, AasFixture.randomIdShort());
        }

        public static TestUnit property(String expression, Function<Submodel, Object> expectedResultAccessor, String targetField, Function<Referable, Object> targetAccessor) {
            return property(expression, expectedResultAccessor, targetField, targetAccessor, AasFixture.randomIdShort());
        }

        public static TestUnit property(String expression, Function<Submodel, Object> expectedResultAccessor, String targetField, Function<Referable, Object> targetAccessor,
                String idShort) {
            return new TestUnit(ExpressionHelper.expression(idShort, targetField, expression), expression, expectedResultAccessor, targetField, targetAccessor, idShort);
        }

    }

    /**
     * Wires a {@link BatchSubmodelTemplateProcessor} against a FA³ST {@link ServiceContext} and records everything the
     * processor persists.
     */
    private static final class ProcessingEnvironment {

        private final BatchSubmodelTemplateProcessor processor;
        private final ServiceContext serviceContext;
        private final Submodel processSubmodel;
        private final CollectingPersistenceListener persistence;
        private boolean connectionsStarted;

        private ProcessingEnvironment(
                BatchSubmodelTemplateProcessor processor,
                ServiceContext serviceContext,
                Submodel processSubmodel,
                CollectingPersistenceListener persistence) {
            this.processor = processor;
            this.serviceContext = serviceContext;
            this.processSubmodel = processSubmodel;
            this.persistence = persistence;
        }


        static ProcessingEnvironment start(byte[] batchTemplate, BatchTemplateProcessingConfig config)
                throws ConfigurationException, EndpointException {
            Submodel processSubmodel = ProcessDT.processDT(batchTemplate, new byte[0]);
            CollectingPersistenceListener persistence = new CollectingPersistenceListener(processSubmodel, BatchDT.holderFor(processSubmodel));
            ServiceContext serviceContext = ServiceContextFixture.get(persistence);

            BatchSubmodelTemplateProcessor processor = new BatchSubmodelTemplateProcessor();
            processor.init(CoreConfig.DEFAULT, config, serviceContext);

            return new ProcessingEnvironment(processor, serviceContext, processSubmodel, persistence);
        }


        ServiceContext serviceContext() {
            return serviceContext;
        }


        boolean registerProcessSubmodel() {
            boolean accepted = processor.accept(processSubmodel);
            if (accepted) {
                processor.add(processSubmodel);
            }
            return accepted;
        }


        boolean hasOperationProvider(String operationIdShort) {
            return serviceContext.getAssetConnectionManager().hasOperationProvider(operationReference(operationIdShort));
        }


        OperationVariable[] invokeCreateBatch(String batchId, Instant start, Instant end, double outputAmount, String outputUnit)
                throws AssetConnectionException {
            return invoke(
                    Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT,
                    BatchDT.createBatchInputs(batchId, start, end, outputAmount, outputUnit),
                    BatchDT.createBatchInoutputs());
        }


        OperationVariable[] invoke(String operationIdShort, OperationVariable[] inputs, OperationVariable[] inoutputs) throws AssetConnectionException {
            startAssetConnections();
            var operationResult = serviceContext.getAssetConnectionManager().invoke(operationReference(operationIdShort), inputs, inoutputs);
            assertTrue(operationResult.isPresent());
            return operationResult.get();
        }


        List<AssetAdministrationShell> savedShells() {
            return persistence.savedShells;
        }


        List<Submodel> savedSubmodels() {
            return persistence.savedSubmodels;
        }


        Submodel savedBatchDT() {
            return persistence.savedSubmodels.stream()
                    .filter(submodel -> ReferenceHelper.equals(submodel.getSemanticId(), Constants.SMT_BATCH_SEMANTIC_ID))
                    .findFirst()
                    .orElseThrow(() -> new NoSuchElementException("no instantiated batch DT was persisted"));
        }


        private Reference operationReference(String operationIdShort) {
            return new ReferenceBuilder()
                    .submodel(processSubmodel)
                    .element(Constants.PROCESS_SERVICES_ID_SHORT)
                    .element(operationIdShort)
                    .build();
        }


        private void startAssetConnections() throws AssetConnectionException {
            if (!connectionsStarted) {
                serviceContext.getAssetConnectionManager().start();
                connectionsStarted = true;
            }
        }
    }

    /**
     * Serves a single process DT and records all shells and submodels the processor persists.
     */
    private static final class CollectingPersistenceListener implements PersistenceListener {

        private final Submodel processSubmodel;
        private final AssetAdministrationShell processShell;
        private final List<AssetAdministrationShell> savedShells = new ArrayList<>();
        private final List<Submodel> savedSubmodels = new ArrayList<>();

        private CollectingPersistenceListener(Submodel processSubmodel, AssetAdministrationShell processShell) {
            this.processSubmodel = processSubmodel;
            this.processShell = processShell;
        }


        @Override
        public Submodel getSubmodel(String id, QueryModifier modifier) {
            return processSubmodel;
        }


        @Override
        public Page<AssetAdministrationShell> getAllAssetAdministrationShells(QueryModifier modifier, PagingInfo paging) {
            return Page.of(processShell);
        }


        @Override
        public void save(AssetAdministrationShell shell) {
            savedShells.add(shell);
        }


        @Override
        public void save(Submodel submodel) {
            savedSubmodels.add(submodel);
        }
    }
}
