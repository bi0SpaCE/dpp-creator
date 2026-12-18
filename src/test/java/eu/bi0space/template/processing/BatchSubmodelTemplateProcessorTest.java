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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.fasterxml.jackson.core.JsonProcessingException;
import de.fraunhofer.iosb.ilt.faaast.client.interfaces.AASRepositoryInterface;
import de.fraunhofer.iosb.ilt.faaast.client.interfaces.SubmodelRepositoryInterface;
import de.fraunhofer.iosb.ilt.faaast.service.Service;
import de.fraunhofer.iosb.ilt.faaast.service.config.CoreConfig;
import de.fraunhofer.iosb.ilt.faaast.service.config.ServiceConfig;
import de.fraunhofer.iosb.ilt.faaast.service.dataformat.SerializationException;
import de.fraunhofer.iosb.ilt.faaast.service.endpoint.http.HttpEndpointConfig;
import de.fraunhofer.iosb.ilt.faaast.service.exception.ConfigurationException;
import de.fraunhofer.iosb.ilt.faaast.service.exception.EndpointException;
import de.fraunhofer.iosb.ilt.faaast.service.filestorage.memory.FileStorageInMemoryConfig;
import de.fraunhofer.iosb.ilt.faaast.service.messagebus.internal.MessageBusInternalConfig;
import de.fraunhofer.iosb.ilt.faaast.service.model.IdShortPath;
import de.fraunhofer.iosb.ilt.faaast.service.persistence.memory.PersistenceInMemoryConfig;
import de.fraunhofer.iosb.ilt.faaast.service.util.PortHelper;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceBuilder;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceHelper;
import eu.bi0space.dpp.creator.BatchSubmodelTemplateProcessor;
import eu.bi0space.dpp.creator.config.BatchTemplateProcessingConfig;
import eu.bi0space.dpp.creator.config.repository.NoAuthDPPRepositoryConfig;
import eu.bi0space.template.processing.config.DCOFConfig;
import eu.bi0space.template.processing.fixture.aas.AasFixture;
import eu.bi0space.template.processing.fixture.aas.AasTemplates;
import eu.bi0space.template.processing.fixture.aas.BatchDT;
import eu.bi0space.template.processing.fixture.aas.ProcessDT;
import eu.bi0space.template.processing.fixture.faaast.OperationResults;
import eu.bi0space.template.processing.fixture.faaast.ProcessingEnvironment;
import eu.bi0space.template.processing.fixture.server.http.service.DCOFHttpServerFixture;
import eu.bi0space.template.processing.fixture.server.http.service.TimeSeriesElement;
import eu.bi0space.template.processing.fixture.templating.TemplatingAssertions;
import eu.bi0space.template.processing.fixture.templating.TemplatingUnits;
import eu.bi0space.template.processing.fixture.templating.TestUnit;
import eu.bi0space.template.processing.util.DPPRepositoryFixture;
import java.net.URI;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.eclipse.digitaltwin.aas4j.v3.model.AssetAdministrationShell;
import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.Environment;
import org.eclipse.digitaltwin.aas4j.v3.model.OperationResult;
import org.eclipse.digitaltwin.aas4j.v3.model.OperationVariable;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementList;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultEnvironment;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultOperation;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultOperationVariable;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultProperty;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultReferenceElement;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodel;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementCollection;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementList;
import org.junit.Rule;
import org.junit.Test;


/**
 * Verifies the {@link BatchSubmodelTemplateProcessor}:
 * <ul>
 * <li>Correctly retrieves data from process (the sensor time series the process collected during the batch)</li>
 * <li>Correctly retrieves data from batch (the metadata of the registered batch submodel)</li>
 * <li>Correctly calls and retrieves data from process services (the process's Sensor service)</li>
 * <li>Correctly stores the DPP instantiated from the given template (the template contains 1 AAS, 1 DPP metadata
 * submodel and 1 content submodel)</li>
 * <li>Correctly stores the DPP at the DPP repository (an actual FA³ST service whose stored DPP is retrieved via the
 * FA³ST client)</li>
 * </ul>
 *
 * // once process services are extracted from AbstractSMTProcessor, get dependency batch-dt-creator and test if
 * process services are really called correctly.
 */
public class BatchSubmodelTemplateProcessorTest {

    private static final String SENSOR_ID = UUID.randomUUID().toString();
    private static final String PROPERTY_NAME = "my-test-property";
    private static final double SENSOR_MEASUREMENT = 42.0;
    private static final double BATCH_OUTPUT_AMOUNT = 42.0;
    private static final String BATCH_OUTPUT_UNIT = "kg";
    private static final String DPP_CONTENT_SPECIFICATION_ID = "urn:example:content-specification-id";
    private static final String CONTENT_SUBMODEL_ID_SHORT = "Content";
    private static final String DPP_METADATA_SUBMODEL_ID_SHORT = "DPPMetadata";

    @Rule
    public final DPPRepositoryFixture dppRepositoryFixture = new DPPRepositoryFixture();
    @Rule
    public final DCOFHttpServerFixture dcofHttp = new DCOFHttpServerFixture();

    /**
     * Verifies that the processor accepts the batch submodel and registers the operation providers for the CreateBatchDPP
     * and CreateProductDPPs operations (the mandatory operations of the batch SMT), and that other submodels are
     * ignored.
     */
    @Test
    public void testOperationRegistration() throws Exception {
        Submodel batchDT = AasTemplates.batchWith(
                Instant.now().minus(5, ChronoUnit.HOURS),
                Instant.now().minus(1, ChronoUnit.HOURS),
                BATCH_OUTPUT_AMOUNT,
                BATCH_OUTPUT_UNIT);
        Submodel processDT = ProcessDT.processDT(new byte[0], new byte[0]);
        var environment = startProcessingEnvironment(processDT, batchDT);

        assertTrue(environment.registerSubmodel());
        assertFalse(environment.accepts(processDT));
        assertTrue(environment.hasOperationProvider(Constants.BATCH_CREATE_BATCH_DPP_ID_SHORT));
        assertTrue(environment.hasOperationProvider(Constants.BATCH_CREATE_PRODUCT_DPPS_ID_SHORT));
    }


    /**
     * Verifies the complete templating mechanism: operation registration, the CreateBatchDPP operation (invoked with
     * only the mandatory UserProvidedProperties argument; all other batch data is read from the registered batch
     * submodel) and the evaluation of all template expressions within the instantiated DPP.
     */
    @Test
    public void testTemplatingMechanismFull() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDT = batchDT(batchStart, batchEnd, BATCH_OUTPUT_AMOUNT, BATCH_OUTPUT_UNIT);
        List<TestUnit> tests = TemplatingUnits.templatingTestCases(SENSOR_ID, PROPERTY_NAME, SENSOR_MEASUREMENT, batchDT);
        stubSensorData(batchStart, batchEnd);
        DPPTemplate dppTemplate = buildDPPTemplate(tests);
        Submodel processDT = ProcessDT.processDT(BatchDT.serialize(batchDT), dppTemplate.content());
        var environment = startProcessingEnvironment(processDT, batchDT);

        assertTrue(environment.registerSubmodel());
        assertTrue(environment.hasOperationProvider(Constants.BATCH_CREATE_BATCH_DPP_ID_SHORT));

        OperationVariable[] operationResult = environment.invoke(
                Constants.BATCH_CREATE_BATCH_DPP_ID_SHORT,
                BatchDT.createBatchInoutputs(),
                BatchDT.createBatchInoutputs());

        assertCreateBatchDPPOperationResult(operationResult, dppTemplate);
        assertPersistedDppEnvironment(environment, dppTemplate);
        TemplatingAssertions.assertExpressionResults(environment.savedSubmodel(dppTemplate.contentSubmodelId()), tests);
        TemplatingAssertions.assertIdOperation(environment.savedSubmodels(), AasTemplates.ADDITIONAL_SUBMODEL_EXPECTED_ID);
    }


    /**
     * Verifies the complete templating mechanism with the DPP repository configured: operation registration, the
     * CreateBatchDPP operation (invoked with only the mandatory UserProvidedProperties argument; all other batch
     * data is read from the registered batch submodel) and the storage of the created DPP's AAS and submodels at
     * the DPP repository. The evaluation of the template itself is covered by {@link #testTemplatingMechanismFull()}
     * - with a repository configured, the processor stores the DPP there instead of the local persistence.
     */
    @Test
    public void testDppStoredAtRemoteRepository() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDT = batchDT(batchStart, batchEnd, BATCH_OUTPUT_AMOUNT, BATCH_OUTPUT_UNIT);
        List<TestUnit> tests = TemplatingUnits.templatingTestCases(SENSOR_ID, PROPERTY_NAME, SENSOR_MEASUREMENT, batchDT);
        stubSensorData(batchStart, batchEnd);
        DPPTemplate dppTemplate = buildDPPTemplate(tests);
        Submodel processDT = ProcessDT.processDT(BatchDT.serialize(batchDT), dppTemplate.content());

        var environment = startProcessingEnvironment(processDT, batchDT, dppRepositoryFixture.baseUri());

        assertTrue(environment.registerSubmodel());
        assertTrue(environment.hasOperationProvider(Constants.BATCH_CREATE_BATCH_DPP_ID_SHORT));

        OperationVariable[] operationResult = environment.invoke(
                Constants.BATCH_CREATE_BATCH_DPP_ID_SHORT,
                BatchDT.createBatchInoutputs(),
                BatchDT.createBatchInoutputs());

        dppRepositoryFixture.assertShellCreated(dppTemplate.aasId());
        dppRepositoryFixture.assertSubmodelCreated(dppTemplate.dppSubmodelId());
        dppRepositoryFixture.assertSubmodelCreated(dppTemplate.contentSubmodelId());
        assertCreateBatchDPPOperationResult(operationResult, dppTemplate);
    }


    /**
     * Verifies that only the DPP is stored at the DPP repository: the FA³ST service under test is itself configured
     * as the DPP repository (via the SMT processor's DPP repository config) and the holder, the process DT and the
     * batch DT are part of its initial model instead of being stored via the repository's HTTP API - only the DPP
     * the CreateBatchDPP operation creates is POSTed to (and retrievable from) the repository.
     */
    @Test
    public void testStoresDPPAtRepository() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDT = batchDT(batchStart, batchEnd, BATCH_OUTPUT_AMOUNT, BATCH_OUTPUT_UNIT);
        stubSensorData(batchStart, batchEnd);
        List<TestUnit> tests = TemplatingUnits.templatingTestCases(SENSOR_ID, PROPERTY_NAME, SENSOR_MEASUREMENT, batchDT);
        DPPTemplate dppTemplate = buildDPPTemplate(tests);
        Submodel processDT = ProcessDT.processDT(BatchDT.serialize(batchDT), dppTemplate.content());
        AssetAdministrationShell holder = AasTemplates.holderFor(processDT, batchDT);

        int dppRepositoryPort = PortHelper.findFreePort();
        Service service = new Service(new ServiceConfig.Builder()
                .core(new CoreConfig.Builder()
                        .requestHandlerThreadPoolSize(2)
                        .operationTimeout(-1)
                        .build())
                .persistence(new PersistenceInMemoryConfig())
                .fileStorage(new FileStorageInMemoryConfig())
                .endpoint(HttpEndpointConfig.builder()
                        .hostname("http://localhost")
                        .pathPrefix("/")
                        .port(dppRepositoryPort)
                        .ssl(false)
                        .sni(false)
                        .build())
                .messageBus(new MessageBusInternalConfig())
                .submodelTemplateProcessor(batchProcessorConfig(URI.create("http://localhost:" + dppRepositoryPort)))
                .build());
        try {
            service.start();

            AASRepositoryInterface aasRepository = new AASRepositoryInterface(new URI(String.format("http://localhost:%d", dppRepositoryPort)));
            SubmodelRepositoryInterface submodelRepository = new SubmodelRepositoryInterface(new URI(String.format("http://localhost:%d", dppRepositoryPort)));
            aasRepository.post(holder);
            submodelRepository.post(processDT);
            submodelRepository.post(batchDT);

            OperationVariable[] userProvidedProperties = BatchDT.createBatchInoutputs();
            OperationResult operationResult = submodelRepository.getSubmodelInterface(batchDT.getId())
                    .invokeOperationSync(IdShortPath.parse(Constants.BATCH_CREATE_BATCH_DPP_ID_SHORT),
                            List.of(userProvidedProperties),
                            List.of(userProvidedProperties),
                            null);

            assertCreateBatchDPPOperationResult(operationResult.getOutputArguments().toArray(OperationVariable[]::new), dppTemplate);
            // the DPP AAS is retrievable from the DPP repository
            AssetAdministrationShell dppAAS = aasRepository.getAll().stream()
                    .filter(x -> Objects.equals(dppTemplate.aasId(), x.getId()))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("no DPP AAS retrievable from the DPP repository"));
            assertTrue(dppAAS.getSubmodels().stream()
                    .map(x -> x.getKeys().getLast().getValue())
                    .anyMatch(dppTemplate.dppSubmodelId()::equals));
            // the DPP metadata submodel and the content submodel with the evaluated test units and identifier
            // expression are retrievable as well
            assertDppMetadataSubmodel(submodelRepository.getSubmodelInterface(dppTemplate.dppSubmodelId()).get());
            TemplatingAssertions.assertExpressionResults(submodelRepository.getSubmodelInterface(dppTemplate.contentSubmodelId()).get(), tests);
            assertEquals(AasTemplates.ADDITIONAL_SUBMODEL_EXPECTED_ID,
                    submodelRepository.getSubmodelInterface(AasTemplates.ADDITIONAL_SUBMODEL_EXPECTED_ID).get().getId());
        }
        finally {
            service.stop();
        }
    }


    /**
     * The DPP template under test: an environment with one AAS, one DPP metadata submodel with the content
     * specification id of the content submodel and one content submodel - the submodel the processor GETs for the
     * DppContext, i.e. the {@code ${this:...}} scope; it contains the given test units, the DPP-own property the
     * {@code ${this:...}} test unit retrieves and an identifier expression its id is evaluated from -.
     */
    private static DPPTemplate buildDPPTemplate(List<TestUnit> tests) throws SerializationException {
        Submodel dppSubmodel = new DefaultSubmodel.Builder()
                .id(AasFixture.randomIdShort())
                .idShort(DPP_METADATA_SUBMODEL_ID_SHORT)
                .semanticId(Constants.DPP_METADATA_V1_SEMANTIC_ID)
                .submodelElements(new DefaultSubmodelElementList.Builder()
                        .idShort(Constants.DPP_METADATA_CONTENT_SPECIFICATION_ID_ID_SHORT)
                        .semanticId(Constants.DPP_METADATA_CONTENT_SPECIFICATION_ID_SEMANTIC_ID)
                        .value(new DefaultProperty.Builder()
                                .idShort(AasFixture.randomIdShort())
                                .valueType(DataTypeDefXsd.STRING)
                                .value(DPP_CONTENT_SPECIFICATION_ID)
                                .build())
                        .build())
                .build();
        DefaultSubmodel.Builder contentBuilder = new DefaultSubmodel.Builder()
                .id(AasTemplates.ADDITIONAL_SUBMODEL_ID)
                .idShort(CONTENT_SUBMODEL_ID_SHORT)
                .semanticId(ReferenceBuilder.global(DPP_CONTENT_SPECIFICATION_ID))
                .submodelElements(TemplatingUnits.dppOwnProperty());
        tests.forEach(test -> contentBuilder.submodelElements(test.submodelElement()));
        Submodel contentSubmodel = BatchDT.attachQualifier(contentBuilder.build(),
                Constants.FIELD_IDENTIFIABLE_ID,
                AasTemplates.ADDITIONAL_SUBMODEL_ID_EXPRESSION);
        AssetAdministrationShell dppAAS = AasTemplates.holderFor(dppSubmodel, contentSubmodel);
        Environment template = new DefaultEnvironment.Builder()
                .assetAdministrationShells(dppAAS)
                .submodels(List.of(dppSubmodel, contentSubmodel))
                .build();
        return new DPPTemplate(dppAAS.getId(), dppSubmodel.getId(), AasTemplates.ADDITIONAL_SUBMODEL_EXPECTED_ID, AasTemplates.serializeEnvironment(template));
    }


    /**
     * The AASEndpoint and DPPEndpoint the CreateBatchDPP operation returned point to the created DPP AAS and to the
     * DPP within the DPP repository (a DPP is identified by the id of its AAS).
     */
    private static void assertCreateBatchDPPOperationResult(OperationVariable[] operationResult, DPPTemplate dppTemplate) {
        assertEquals(2, operationResult.length);
        Property aasEndpoint = OperationResults.operationResultProperty(operationResult, Constants.BATCH_CREATE_BATCH_DPP_AAS_ENDPOINT_ID_SHORT);
        Property dppEndpoint = OperationResults.operationResultProperty(operationResult, Constants.BATCH_CREATE_BATCH_DPP_DPP_ENDPOINT_ID_SHORT);
        assertEquals(dppTemplate.aasId(), OperationResults.endpointIdentifier(aasEndpoint.getValue()));
        assertEquals(dppTemplate.aasId(), OperationResults.endpointIdentifier(dppEndpoint.getValue()));
    }


    /**
     * The DPP environment instantiated from the template (1 AAS with its DPP submodels) was persisted.
     */
    private static void assertPersistedDppEnvironment(ProcessingEnvironment<?> environment, DPPTemplate dppTemplate) {
        AssetAdministrationShell dppAAS = environment.savedShell(dppTemplate.aasId());
        assertTrue(dppAAS.getSubmodels().stream()
                .map(x -> x.getKeys().getLast().getValue())
                .anyMatch(dppTemplate.dppSubmodelId()::equals));
        assertDppMetadataSubmodel(environment.savedSubmodel(dppTemplate.dppSubmodelId()));
        TemplatingAssertions.assertIdOperation(environment.savedSubmodels(), AasTemplates.ADDITIONAL_SUBMODEL_EXPECTED_ID);
    }


    /**
     * The given submodel is the DPP metadata submodel with the content specification ids of its content submodels.
     */
    private static void assertDppMetadataSubmodel(Submodel dppSubmodel) {
        assertTrue(ReferenceHelper.equals(Constants.DPP_METADATA_V1_SEMANTIC_ID, dppSubmodel.getSemanticId()));
        SubmodelElementList contentSpecificationIds = (SubmodelElementList) dppSubmodel.getSubmodelElements().stream()
                .filter(x -> Objects.equals(x.getIdShort(), Constants.DPP_METADATA_CONTENT_SPECIFICATION_ID_ID_SHORT))
                .findFirst()
                .orElseThrow();
        assertTrue(ReferenceHelper.equals(Constants.DPP_METADATA_CONTENT_SPECIFICATION_ID_SEMANTIC_ID, contentSpecificationIds.getSemanticId()));
        assertEquals(List.of(DPP_CONTENT_SPECIFICATION_ID),
                contentSpecificationIds.getValue().stream()
                        .map(Property.class::cast)
                        .map(Property::getValue)
                        .toList());
    }


    /**
     * The batch the CreateBatchDPP operation is invoked on: the batch SMT submodel with its typed metadata
     * properties, the CreateBatchDPP operation (declaring the UserProvidedProperties argument it requires and the
     * endpoints it returns), the CreateProductDPPs operation, the user-provided properties and the BatchDPP
     * reference the created DPP endpoint is stored in.
     */
    private static Submodel batchDT(Instant batchStart, Instant batchEnd, double outputAmount, String outputUnit) {
        return new DefaultSubmodel.Builder()
                .id(AasFixture.randomIdShort())
                .semanticId(Constants.SMT_BATCH_SEMANTIC_ID)
                .submodelElements(new DefaultProperty.Builder()
                        .idShort(Constants.BATCH_START_ID_SHORT)
                        .valueType(DataTypeDefXsd.DATE_TIME)
                        .value(AasTemplates.toIso(batchStart))
                        .build())
                .submodelElements(new DefaultProperty.Builder()
                        .idShort(Constants.BATCH_END_ID_SHORT)
                        .valueType(DataTypeDefXsd.DATE_TIME)
                        .value(AasTemplates.toIso(batchEnd))
                        .build())
                .submodelElements(new DefaultProperty.Builder()
                        .idShort(Constants.BATCH_OUTPUT_AMOUNT_ID_SHORT)
                        .valueType(DataTypeDefXsd.DOUBLE)
                        .value(Double.toString(outputAmount))
                        .build())
                .submodelElements(new DefaultProperty.Builder()
                        .idShort(Constants.BATCH_OUTPUT_UNIT_ID_SHORT)
                        .valueType(DataTypeDefXsd.STRING)
                        .value(outputUnit)
                        .build())
                .submodelElements(new DefaultOperation.Builder()
                        .idShort(Constants.BATCH_CREATE_BATCH_DPP_ID_SHORT)
                        .semanticId(Constants.BATCH_CREATE_BATCH_DPP_SEMANTIC_ID)
                        .inputVariables(operationVariable(userProvidedProperties()))
                        .inoutputVariables(operationVariable(userProvidedProperties()))
                        .outputVariables(operationVariable(new DefaultProperty.Builder()
                                .idShort(Constants.BATCH_CREATE_BATCH_DPP_AAS_ENDPOINT_ID_SHORT)
                                .semanticId(Constants.BATCH_CREATE_BATCH_DPP_AAS_ENDPOINT_SEMANTIC_ID)
                                .valueType(DataTypeDefXsd.STRING)
                                .build()))
                        .outputVariables(operationVariable(new DefaultProperty.Builder()
                                .idShort(Constants.BATCH_CREATE_BATCH_DPP_DPP_ENDPOINT_ID_SHORT)
                                .semanticId(Constants.BATCH_CREATE_BATCH_DPP_DPP_ENDPOINT_SEMANTIC_ID)
                                .valueType(DataTypeDefXsd.STRING)
                                .build()))
                        .build())
                .submodelElements(new DefaultOperation.Builder()
                        .idShort(Constants.BATCH_CREATE_PRODUCT_DPPS_ID_SHORT)
                        .semanticId(Constants.BATCH_CREATE_PRODUCT_DPPS_SEMANTIC_ID)
                        .build())
                .submodelElements(new DefaultSubmodelElementList.Builder()
                        .idShort(Constants.BATCH_USER_PROVIDED_PROPERTIES_ID_SHORT)
                        .build())
                .submodelElements(new DefaultSubmodelElementCollection.Builder()
                        .idShort(Constants.BATCH_BATCH_DPP_ID_SHORT)
                        .value(List.of(
                                new DefaultReferenceElement.Builder()
                                        .idShort(Constants.BATCH_BATCH_DPP_AAS_ENDPOINT_ID_SHORT)
                                        .value(ReferenceBuilder.global("placeholder"))
                                        .build(),
                                new DefaultReferenceElement.Builder()
                                        .idShort(Constants.BATCH_BATCH_DPP_DPP_ENDPOINT_ID_SHORT)
                                        .value(ReferenceBuilder.global("placeholder"))
                                        .build()))
                        .build())
                .submodelElements(new DefaultSubmodelElementList.Builder()
                        .idShort(Constants.BATCH_PRODUCT_DPPS_ID_SHORT)
                        .value(new DefaultSubmodelElementCollection.Builder()
                                .value(List.of(
                                        new DefaultReferenceElement.Builder()
                                                .idShort(Constants.BATCH_BATCH_DPP_AAS_ENDPOINT_ID_SHORT)
                                                .build(),
                                        new DefaultReferenceElement.Builder()
                                                .idShort(Constants.BATCH_BATCH_DPP_DPP_ENDPOINT_ID_SHORT)
                                                .build()))
                                .build())
                        .build())
                .build();
    }


    private static OperationVariable operationVariable(SubmodelElement value) {
        return new DefaultOperationVariable.Builder()
                .value(value)
                .build();
    }


    private static SubmodelElement userProvidedProperties() {
        return new DefaultSubmodelElementList.Builder()
                .idShort(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT)
                .build();
    }


    private ProcessingEnvironment<BatchTemplateProcessingConfig> startProcessingEnvironment(Submodel processDT, Submodel batchDT)
            throws ConfigurationException, EndpointException {
        return startProcessingEnvironment(processDT, batchDT, null);
    }


    private ProcessingEnvironment<BatchTemplateProcessingConfig> startProcessingEnvironment(Submodel processDT, Submodel batchDT, URI dppRepoUri)
            throws ConfigurationException, EndpointException {
        return ProcessingEnvironment.start(
                new BatchSubmodelTemplateProcessor(),
                batchProcessorConfig(dppRepoUri),
                List.of(processDT, batchDT),
                batchDT);
    }


    private void stubSensorData(Instant start, Instant end) throws JsonProcessingException {
        List<TimeSeriesElement> measurements = List.of(new TimeSeriesElement(Instant.now(), SENSOR_MEASUREMENT));
        dcofHttp.doReturnSensorData(SENSOR_ID, PROPERTY_NAME, AasTemplates.toIso(start), AasTemplates.toIso(end), measurements);
    }


    /**
     * The DPP template under test together with the identifiers of the DPP AAS, the DPP metadata submodel and the
     * content submodel it contains. The content submodel's id is set by an identifier expression, so its
     * identifier is the one the expression evaluates to.
     */
    private record DPPTemplate(String aasId, String dppSubmodelId, String contentSubmodelId, byte[] content) {}


    /**
     * The processor configuration with the DCOF data collection endpoint and, if given, the DPP repository endpoint.
     */
    private BatchTemplateProcessingConfig batchProcessorConfig(URI dppRepositoryEndpoint) {
        BatchTemplateProcessingConfig.Builder config = BatchTemplateProcessingConfig.builder()
                .dataCollectionConfig(DCOFConfig.builder().restEndpoint(dcofHttp.baseUri().toString()).build());
        if (Objects.nonNull(dppRepositoryEndpoint)) {
            config.dppRepositoryConfig(new NoAuthDPPRepositoryConfig(dppRepositoryEndpoint.toString()));
        }
        return config.build();
    }
}
