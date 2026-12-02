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
package eu.bi0space.dpp.creator;

import com.google.common.net.MediaType;
import de.fraunhofer.iosb.ilt.faaast.service.dataformat.DeserializationException;
import de.fraunhofer.iosb.ilt.faaast.service.dataformat.EnvironmentSerializationManager;
import de.fraunhofer.iosb.ilt.faaast.service.model.IdShortPath;
import de.fraunhofer.iosb.ilt.faaast.service.model.SemanticIdPath;
import de.fraunhofer.iosb.ilt.faaast.service.model.exception.AmbiguousElementException;
import de.fraunhofer.iosb.ilt.faaast.service.model.exception.ResourceNotFoundException;
import de.fraunhofer.iosb.ilt.faaast.service.model.serialization.DataFormat;
import de.fraunhofer.iosb.ilt.faaast.service.util.EnvironmentHelper;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceBuilder;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceHelper;
import eu.bi0space.dpp.creator.config.BatchTemplateProcessingConfig;
import eu.bi0space.template.processing.AbstractTemplatingSubmodelTemplateProcessor;
import eu.bi0space.template.processing.Constants;
import eu.bi0space.template.processing.exception.TemplateException;
import eu.bi0space.template.processing.model.LambdaConnectionOperationInfo;
import eu.bi0space.template.processing.model.OperationInfo;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.eclipse.digitaltwin.aas4j.v3.model.Blob;
import org.eclipse.digitaltwin.aas4j.v3.model.Environment;
import org.eclipse.digitaltwin.aas4j.v3.model.OperationVariable;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.aas4j.v3.model.Reference;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


/**
 * Implementation of {@link de.fraunhofer.iosb.ilt.faaast.service.filestorage.FileStorage} for file system storage.
 */
public class BatchSubmodelTemplateProcessor extends AbstractTemplatingSubmodelTemplateProcessor<BatchTemplateProcessingConfig> {

    private static final Logger LOGGER = LoggerFactory.getLogger(BatchSubmodelTemplateProcessor.class);

    @Override
    public boolean accept(Submodel submodel) {
        return Objects.nonNull(submodel) && ReferenceHelper.equals(submodel.getSemanticId(), Constants.SMT_BATCH_SEMANTIC_ID);
    }


    @Override
    protected Map<IdShortPath, OperationInfo> getMandatoryOperations() {
        return Map.of(
                IdShortPath.builder()
                        .path(Constants.BATCH_CREATE_BATCH_DPP_ID_SHORT)
                        .build(),
                new LambdaConnectionOperationInfo(this::createBatchDPPOperation),
                IdShortPath.builder()
                        .path(Constants.BATCH_CREATE_PRODUCT_DPPS_ID_SHORT)
                        .build(),
                new LambdaConnectionOperationInfo(this::createProductDPPsOperation));
    }


    @Override
    protected Map<IdShortPath, OperationInfo> getOptionalOperations() {
        return Map.of();
    }


    @Override
    public boolean add(Submodel submodel) {
        submodels.put(submodel.getId(), submodel);
        connectionManager.syncOperations(submodel);
        return false;
    }


    @Override
    public boolean update(Submodel submodel) {
        submodels.put(submodel.getId(), submodel);
        connectionManager.syncOperations(submodel);
        return false;
    }


    @Override
    public boolean delete(Submodel submodel) {
        submodels.remove(submodel.getId());
        connectionManager.delete(submodel.getId());
        return false;
    }


    private OperationVariable[] createBatchDPPOperation(Submodel batch, OperationVariable[] input, OperationVariable[] inoutput) {
        if (Objects.isNull(input) || input.length == 0) {
            throw new IllegalArgumentException("missing input arguments (expected: 3, found: 0)");
        }
        throw new UnsupportedOperationException("not implemented yet");
        // find process SMT - no direct link - should create in model or implicit via same AAS?

        // check template for exactly 1 AAS & 1 submodel DPP metadata + n submodels
        //        String batchId = getMandatoryProperty(Constants.PROCESS_CREATE_BATCH_DT_BATCH_ID_ID_SHORT, DataTypeDefXsd.STRING, input).getValue();
        //        Instant start = parseDateTime(getMandatoryProperty(Constants.PROCESS_CREATE_BATCH_DT_START_ID_SHORT, DataTypeDefXsd.DATE_TIME, input).getValue());
        //        Instant end = parseDateTime(getMandatoryProperty(Constants.PROCESS_CREATE_BATCH_DT_END_ID_SHORT, DataTypeDefXsd.DATE_TIME, input).getValue());
        //        double outputAmount = Double.parseDouble(getMandatoryProperty(Constants.PROCESS_CREATE_BATCH_DT_OUTPUT_AMOUNT_ID_SHORT, DataTypeDefXsd.DOUBLE, input).getValue());
        //        String outputUnit = getMandatoryProperty(Constants.PROCESS_CREATE_BATCH_DT_OUTPUT_UNIT_ID_SHORT, DataTypeDefXsd.STRING, input).getValue();
        //        Map<Reference, String> userProvidedPropertyValues = userProvidedPropertiesFromAas(
        //                getMandatoryElement(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT, input, DefaultSubmodelElementList.class));
        //        SubmodelElementList parameterUserProvidedProperty = getMandatoryElement(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT, inoutput, SubmodelElementList.class);
        //        try {
        //            Environment template = instantiateBatchTemplate(batch.getId(), start, end, outputAmount, outputUnit, userProvidedPropertyValues);
        //            save(template, serviceContext);
        //            Submodel batchSubmodel = template.getSubmodels().stream()
        //                    .filter(x -> ReferenceHelper.equals(x.getSemanticId(), Constants.SMT_BATCH_SEMANTIC_ID))
        //                    .findFirst()
        //                    .get();
        //            AssetAdministrationShell aas = findParent(batch.getId());
        //            aas.getSubmodels().add(ReferenceBuilder.forSubmodel(batchSubmodel));
        //            serviceContext.getPersistence().save(aas);
        //            return new OperationVariable[] {
        //                    new DefaultOperationVariable.Builder()
        //                            .value(new DefaultProperty.Builder()
        //                                    .idShort(Constants.PROCESS_CREATE_BATCH_DT_BATCH_ENDPOINT_ID_SHORT)
        //                                    .value(getSubmodelEndpoint(batchSubmodel.getId()))
        //                                    .build())
        //                            .build()
        //            };
        //        }
        //        catch (MissingUserInputException e) {
        //            parameterUserProvidedProperty.setValue(userProvidedPropertiesAsAas(e.getUserProvidedProperties()));
        //            throw e;
        //        }
        //        catch (AmbiguousElementException | DeserializationException | ResourceNotFoundException e) {
        //            throw new RuntimeException(String.format("Failed to create batch (processId: %s, reason: error instantiating batch template",
        //                    batch.getId()), e);
        //        }
        //        catch (PersistenceException e) {
        //            throw new RuntimeException(String.format("Failed to create batch (processId: %s, reason: unable to add new submodel to AAS",
        //                    batch.getId()), e);
        //        }
        // return AASEndpoint, DPPEndpoint
    }


    private OperationVariable[] createProductDPPsOperation(Submodel batch, OperationVariable[] input, OperationVariable[] inoutput) {
        throw new UnsupportedOperationException("not implemented yet");
    }


    private Environment instantiateBatchTemplate(
                                                 String processSubmodelId,
                                                 Instant start,
                                                 Instant end,
                                                 double outputAmount,
                                                 String outputUnit,
                                                 Map<Reference, String> userProvidedPropertyValues)
            throws AmbiguousElementException, DeserializationException, ResourceNotFoundException {
        // get batch SM
        Submodel processSubmodel = submodels.get(processSubmodelId);
        Blob batchTemplate = SemanticIdPath.builder()
                // TODO kind-of-bug: if two blobs exist (e.g., batch/dpp template), and both have no idShort, one is selected at random
                //      nowhere along the SemanticIdPath - EnvironmentHelper - ReferenceHelper line is checked if idShort == null
                .semanticId(Constants.PROCESS_BATCH_DT_TEMPLATE_SEMANTIC_ID)
                .build()
                .resolveUnique(processSubmodel, Blob.class);
        Environment template = EnvironmentSerializationManager
                .deserializerFor(DataFormat.forContentType(MediaType.parse(batchTemplate.getContentType())))
                .read(new ByteArrayInputStream(batchTemplate.getValue()))
                .getEnvironment();
        // identify batch submodel
        List<Submodel> batchSubmodels = template.getSubmodels().stream()
                .filter(x -> ReferenceHelper.equals(x.getSemanticId(), Constants.SMT_BATCH_SEMANTIC_ID))
                .toList();
        if (batchSubmodels.size() != 1) {
            throw new TemplateException(String.format("batch DT template must contain exactly one submodel with semanticId '%s' (actual: %d)",
                    ReferenceHelper.asString(Constants.SMT_BATCH_SEMANTIC_ID),
                    batchSubmodels.size()));
        }
        Submodel batchSubmodel = batchSubmodels.getFirst();
        // set batch metadata
        EnvironmentHelper.resolve(ReferenceBuilder.forSubmodel(batchSubmodel.getId(), Constants.BATCH_START_ID_SHORT), batchSubmodel, Property.class)
                .setValue(DateTimeFormatter.ISO_INSTANT.format(start));
        EnvironmentHelper.resolve(ReferenceBuilder.forSubmodel(batchSubmodel.getId(), Constants.BATCH_END_ID_SHORT), batchSubmodel, Property.class)
                .setValue(DateTimeFormatter.ISO_INSTANT.format(end));
        EnvironmentHelper.resolve(ReferenceBuilder.forSubmodel(batchSubmodel.getId(), Constants.BATCH_OUTPUT_AMOUNT_ID_SHORT), batchSubmodel, Property.class)
                .setValue(Double.toString(outputAmount));
        EnvironmentHelper.resolve(ReferenceBuilder.forSubmodel(batchSubmodel.getId(), Constants.BATCH_OUTPUT_UNIT_ID_SHORT), batchSubmodel, Property.class)
                .setValue(outputUnit);
        // TODO batchSubmodel was null, is it allowed to just pass the batchSubmodel in this stage?
        return instantiateTemplate(processSubmodel, batchSubmodel, template, start, end, userProvidedPropertyValues);
    }

}
