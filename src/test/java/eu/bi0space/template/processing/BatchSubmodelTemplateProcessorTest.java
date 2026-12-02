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
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceHelper;
import eu.bi0space.dpp.creator.BatchSubmodelTemplateProcessor;
import eu.bi0space.dpp.creator.config.BatchTemplateProcessingConfig;
import eu.bi0space.template.processing.config.DCOFConfig;
import eu.bi0space.template.processing.config.DigitalTaggingConfig;
import eu.bi0space.template.processing.config.MFTConfig;
import eu.bi0space.template.processing.config.SCESConfig;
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
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultEnvironment;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultProperty;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodel;
import org.junit.Rule;
import org.junit.Test;


/**
 * Verifies the {@link BatchSubmodelTemplateProcessor}:
 * <ul>
 * <li>Correctly retrieves data from process (the sensor time series the process collected during the batch)</li>
 * <li>Correctly retrieves data from batch (the metadata of the registered batch submodel)</li>
 * <li>Correctly calls and retrieves data from process services (the process's Sensor service)</li>
 * <li>Correctly stores the DPP instantiated from the given template (the template contains 1 AAS, 1 DPP metadata
 * submodel and n content submodels)</li>
 * <li>Correctly stores the DPP at the DPP repository (an actual FA³ST service whose stored DPP is retrieved via the
 * FA³ST client)</li>
 * </ul>
 */
public class BatchSubmodelTemplateProcessorTest {

    private static final String DCOF_MQTT_ENDPOINT = "tcp://localhost:1883";
    private static final String DIGITAL_TAGGING_ENDPOINT = "http://localhost:5003";
    private static final String MATERIAL_FLOW_ENDPOINT = "http://localhost:5001";
    private static final String SCES_ENDPOINT = "http://localhost:5004";

    private static final String SENSOR_ID = UUID.randomUUID().toString();
    private static final double SENSOR_MEASUREMENT = 42.0;
    private static final double BATCH_OUTPUT_AMOUNT = 42.0;
    private static final String BATCH_OUTPUT_UNIT = "kg";
    private static final String DPP_CONTENT_SPECIFICATION_ID = "urn:example:content-specification-id";
    private static final String CONTENT_SUBMODEL_ID_SHORT = "Content";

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
     * Verifies the complete templating mechanism: operation registration, the CreateBatchDPP operation (invoked
     * without any input; all batch data is read from the registered batch submodel) and the evaluation of all
     * template expressions within the instantiated DPP.
     */
    @Test
    public void testTemplatingMechanismFull() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDT = AasTemplates.batchWith(batchStart, batchEnd, BATCH_OUTPUT_AMOUNT, BATCH_OUTPUT_UNIT);
        List<TestUnit> tests = TemplatingUnits.templatingTestCases(SENSOR_ID, SENSOR_MEASUREMENT, batchDT);
        stubSensorData(batchStart, batchEnd);
        DPPTemplate dppTemplate = buildDPPTemplate(tests);
        Submodel processDT = ProcessDT.processDT(BatchDT.serialize(batchDT), dppTemplate.content());
        var environment = startProcessingEnvironment(processDT, batchDT);

        assertTrue(environment.registerSubmodel());
        assertTrue(environment.hasOperationProvider(Constants.BATCH_CREATE_BATCH_DPP_ID_SHORT));

        OperationVariable[] operationResult = environment.invoke(
                Constants.BATCH_CREATE_BATCH_DPP_ID_SHORT,
                new OperationVariable[0],
                new OperationVariable[0]);

        assertCreateBatchDPPOperationResult(operationResult, dppTemplate);
        assertPersistedDppEnvironment(environment, dppTemplate);
        TemplatingAssertions.assertExpressionResults(environment.savedSubmodel(dppTemplate.contentSubmodelId()), tests);
        TemplatingAssertions.assertIdOperation(environment.savedSubmodels(), AasTemplates.ADDITIONAL_SUBMODEL_EXPECTED_ID);
    }


    /**
     * Verifies that the created DPP is stored at the DPP repository and can be retrieved from there: a real FA³ST
     * service acts as the DPP repository, the batch is registered via its HTTP API and the DPP created by the
     * CreateBatchDPP operation is retrieved via the FA³ST client.
     */
    @Test
    public void testStoresDPPAtRepository() throws Exception {
        Instant batchStart = Instant.now().minus(5, ChronoUnit.HOURS);
        Instant batchEnd = Instant.now().minus(1, ChronoUnit.HOURS);
        Submodel batchDT = AasTemplates.batchWith(batchStart, batchEnd, BATCH_OUTPUT_AMOUNT, BATCH_OUTPUT_UNIT);
        List<TestUnit> tests = TemplatingUnits.templatingTestCases(SENSOR_ID, SENSOR_MEASUREMENT, batchDT);
        stubSensorData(batchStart, batchEnd);
        DPPTemplate dppTemplate = buildDPPTemplate(tests);
        Submodel processDT = ProcessDT.processDT(BatchDT.serialize(batchDT), dppTemplate.content());
        AssetAdministrationShell holder = AasTemplates.holderFor(processDT, batchDT);

        int port = PortHelper.findFreePort();
        Service service = new Service(new ServiceConfig.Builder()
                .core(new CoreConfig.Builder()
                        .requestHandlerThreadPoolSize(2)
                        .operationTimeout(-1)
                        .build())
                .persistence(new PersistenceInMemoryConfig())
                .fileStorage(new FileStorageInMemoryConfig())
                .endpoint(HttpEndpointConfig.builder()
                        .hostname("http://localhost")
                        .port(port)
                        .ssl(false)
                        .sni(false)
                        .build())
                .messageBus(new MessageBusInternalConfig())
                .submodelTemplateProcessor(batchProcessorConfig(dcofHttp.uri("/")))
                .build());
        try {
            service.start();

            AASRepositoryInterface aasRepository = new AASRepositoryInterface(new URI(String.format("http://localhost:%d", port)));
            SubmodelRepositoryInterface submodelRepository = new SubmodelRepositoryInterface(new URI(String.format("http://localhost:%d", port)));
            aasRepository.post(holder);
            submodelRepository.post(processDT);
            submodelRepository.post(batchDT);

            OperationResult operationResult = submodelRepository.getSubmodelInterface(batchDT.getId())
                    .invokeOperationSync(IdShortPath.parse(Constants.BATCH_CREATE_BATCH_DPP_ID_SHORT), List.of(), List.of(), null);

            assertCreateBatchDPPOperationResult(operationResult.getOutputArguments().toArray(OperationVariable[]::new), dppTemplate);
            // the DPP AAS is retrievable from the DPP repository
            AssetAdministrationShell dppAAS = aasRepository.getAll().stream()
                    .filter(x -> Objects.equals(dppTemplate.aasId(), x.getId()))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("no DPP AAS retrievable from the DPP repository"));
            assertTrue(dppAAS.getSubmodels().stream()
                    .map(x -> x.getKeys().getLast().getValue())
                    .anyMatch(dppTemplate.dppSubmodelId()::equals));
            // the DPP metadata submodel, the content submodel and the submodel with the evaluated identifier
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
     * The DPP template under test: an environment with one AAS, one DPP metadata submodel, one content submodel with
     * the given test units and the DPP-own property the {@code ${this:...}} test unit retrieves, and one submodel
     * with an identifier expression.
     */
    private static DPPTemplate buildDPPTemplate(List<TestUnit> tests) throws SerializationException {
        Submodel dppSubmodel = new DefaultSubmodel.Builder()
                .id(AasFixture.randomIdShort())
                .idShort(Constants.BATCH_BATCH_DPP_ID_SHORT)
                .semanticId(Constants.DPP_METADATA_V1_SEMANTIC_ID)
                .submodelElements(new DefaultProperty.Builder()
                        .idShort(Constants.DPP_METADATA_CONTENT_SPECIFICATION_ID_ID_SHORT)
                        .valueType(DataTypeDefXsd.STRING)
                        .value(DPP_CONTENT_SPECIFICATION_ID)
                        .build())
                .build();
        DefaultSubmodel.Builder contentBuilder = new DefaultSubmodel.Builder()
                .id(AasFixture.randomIdShort())
                .idShort(CONTENT_SUBMODEL_ID_SHORT)
                .submodelElements(TemplatingUnits.dppOwnProperty());
        tests.forEach(test -> contentBuilder.submodelElements(test.submodelElement()));
        Submodel contentSubmodel = contentBuilder.build();
        Submodel additionalSubmodel = AasTemplates.submodelWithIdentifierExpression();
        AssetAdministrationShell dppAAS = AasTemplates.holderFor(dppSubmodel, contentSubmodel, additionalSubmodel);
        Environment template = new DefaultEnvironment.Builder()
                .assetAdministrationShells(dppAAS)
                .submodels(List.of(dppSubmodel, contentSubmodel, additionalSubmodel))
                .build();
        return new DPPTemplate(dppAAS.getId(), dppSubmodel.getId(), contentSubmodel.getId(), AasTemplates.serializeEnvironment(template));
    }


    /**
     * The AASEndpoint and DPPEndpoint the CreateBatchDPP operation returned point to the created DPP AAS and to the
     * DPP metadata submodel.
     */
    private static void assertCreateBatchDPPOperationResult(OperationVariable[] operationResult, DPPTemplate dppTemplate) {
        assertEquals(2, operationResult.length);
        Property aasEndpoint = OperationResults.operationResultProperty(operationResult, Constants.BATCH_CREATE_BATCH_DPP_AAS_ENDPOINT_ID_SHORT);
        Property dppEndpoint = OperationResults.operationResultProperty(operationResult, Constants.BATCH_CREATE_BATCH_DPP_DPP_ENDPOINT_ID_SHORT);
        assertEquals(dppTemplate.aasId(), OperationResults.endpointIdentifier(aasEndpoint.getValue()));
        assertEquals(dppTemplate.dppSubmodelId(), OperationResults.endpointIdentifier(dppEndpoint.getValue()));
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
     * The given submodel is the DPP metadata submodel with its content specification id.
     */
    private static void assertDppMetadataSubmodel(Submodel dppSubmodel) {
        assertTrue(ReferenceHelper.equals(Constants.DPP_METADATA_V1_SEMANTIC_ID, dppSubmodel.getSemanticId()));
        assertEquals(DPP_CONTENT_SPECIFICATION_ID,
                AasTemplates.propertyByIdShort(dppSubmodel, Constants.DPP_METADATA_CONTENT_SPECIFICATION_ID_ID_SHORT).getValue());
    }


    private ProcessingEnvironment<BatchTemplateProcessingConfig> startProcessingEnvironment(Submodel processDT, Submodel batchDT)
            throws ConfigurationException, EndpointException {
        return ProcessingEnvironment.start(
                new BatchSubmodelTemplateProcessor(),
                batchProcessorConfig(dcofHttp.uri("/")),
                List.of(processDT, batchDT),
                batchDT);
    }


    private void stubSensorData(Instant start, Instant end) throws JsonProcessingException {
        List<TimeSeriesElement> measurements = List.of(new TimeSeriesElement(Instant.now(), SENSOR_MEASUREMENT));
        dcofHttp.doReturnSensorData(SENSOR_ID, AasTemplates.toIso(start), AasTemplates.toIso(end), measurements);
    }


    /**
     * The DPP template under test together with the identifiers of the DPP AAS and the DPP metadata submodel it
     * contains.
     */
    private record DPPTemplate(String aasId, String dppSubmodelId, String contentSubmodelId, byte[] content) {}


    private BatchTemplateProcessingConfig batchProcessorConfig(URI dcofEndpoint) {
        return BatchTemplateProcessingConfig.builder()
                .dataCollectionConfig(DCOFConfig.builder()
                        .restEndpoint(dcofEndpoint.toString())
                        .mqttEndpoint(DCOF_MQTT_ENDPOINT)
                        .build())
                .digitalTaggingConfig(DigitalTaggingConfig.builder().endpoint(DIGITAL_TAGGING_ENDPOINT).build())
                .materialFlowConfig(MFTConfig.builder().endpoint(MATERIAL_FLOW_ENDPOINT).build())
                .scesConfig(SCESConfig.builder().endpoint(SCES_ENDPOINT).build())
                .build();
    }
}
