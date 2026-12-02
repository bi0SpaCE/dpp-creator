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
import de.fraunhofer.iosb.ilt.faaast.service.model.api.modifier.QueryModifier;
import de.fraunhofer.iosb.ilt.faaast.service.model.exception.AmbiguousElementException;
import de.fraunhofer.iosb.ilt.faaast.service.model.exception.PersistenceException;
import de.fraunhofer.iosb.ilt.faaast.service.model.exception.ResourceNotFoundException;
import de.fraunhofer.iosb.ilt.faaast.service.model.serialization.DataFormat;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceBuilder;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceHelper;
import eu.bi0space.dpp.creator.config.BatchTemplateProcessingConfig;
import eu.bi0space.template.processing.AbstractTemplatingSubmodelTemplateProcessor;
import eu.bi0space.template.processing.Constants;
import eu.bi0space.template.processing.exception.MissingUserInputException;
import eu.bi0space.template.processing.exception.TemplateException;
import eu.bi0space.template.processing.model.LambdaConnectionOperationInfo;
import eu.bi0space.template.processing.model.OperationInfo;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.eclipse.digitaltwin.aas4j.v3.model.AssetAdministrationShell;
import org.eclipse.digitaltwin.aas4j.v3.model.Blob;
import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.Environment;
import org.eclipse.digitaltwin.aas4j.v3.model.KeyTypes;
import org.eclipse.digitaltwin.aas4j.v3.model.OperationVariable;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.aas4j.v3.model.Reference;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementList;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultOperationVariable;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultProperty;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementList;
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


    private Submodel getProcess(Submodel batch) {
        try {
            AssetAdministrationShell aas = super.findParent(batch.getId());
            for (Reference reference: aas.getSubmodels()) {
                Submodel submodel = serviceContext.getPersistence().getSubmodel(ReferenceHelper.findFirstKeyType(reference, KeyTypes.SUBMODEL), QueryModifier.MINIMAL);
                if (ReferenceHelper.equals(Constants.PROCESS_BATCH_DT_TEMPLATE_SEMANTIC_ID, submodel.getSemanticId())) {
                    return submodel;
                }
            }
            throw new TemplateException("Failed to find Process DT for Batch DT");
        }
        catch (PersistenceException | ResourceNotFoundException e) {
            throw new TemplateException("Failed to find Process DT for Batch DT", e);
        }
    }


    private void validateDPPTemplate(Environment environment) {
        // must have exactly 1 AAS, 1 AAS metadata submodel, n submodels, submodels from metadata present
        if (Objects.isNull(environment) || Objects.isNull(environment.getAssetAdministrationShells()) || environment.getAssetAdministrationShells().size() != 1) {
            throw new TemplateException("DPP template must contain exactly 1 AAS");
        }
        if (Objects.isNull(environment.getSubmodels()) || environment.getSubmodels().isEmpty()) {
            throw new TemplateException("DPP template must contain exactly one submodel of type DPP Metadata (found: 0)");
        }
        List<Submodel> dppMetadataSubmodels = environment.getSubmodels().stream()
                .filter(x -> ReferenceHelper.equals(Constants.DPP_METADATA_V1_SEMANTIC_ID, x.getSemanticId())
                        || ReferenceHelper.equals(Constants.DPP_METADATA_V2_SEMANTIC_ID, x.getSemanticId()))
                .toList();
        if (dppMetadataSubmodels.size() != 1) {
            throw new TemplateException(String.format("DPP template must contain exactly one submodel of type DPP Metadata (found: %d)", dppMetadataSubmodels.size()));
        }
        Submodel dppMetadata = dppMetadataSubmodels.getFirst();
        // TODO could check granularity to be Item or Batch - requires more input to this method
        SubmodelElementList contentSpecificationId = null;
        try {
            contentSpecificationId = SemanticIdPath.builder()
                    .semanticId(Constants.DPP_METADATA_CONTENT_SPECIFICATION_ID_SEMANTIC_ID)
                    .build()
                    .resolveUnique(dppMetadata, SubmodelElementList.class);
        }
        catch (IllegalArgumentException e) {
            throw new TemplateException(String.format("DPP template must contain property one submodel of type DPP Metadata (found: %d)", dppMetadataSubmodels.size()));
        }
        if (Objects.isNull(contentSpecificationId)) {
            throw new TemplateException(
                    String.format("DPP template must contain property %s of type SubmodelELementList", Constants.DPP_METADATA_CONTENT_SPECIFICATION_ID_ID_SHORT));
        }
        List<String> contentSpecificationIds = contentSpecificationId.getValue().stream()
                .filter(Objects::nonNull)
                .filter(Property.class::isInstance)
                .map(Property.class::cast)
                .filter(x -> x.getValueType() == DataTypeDefXsd.STRING)
                .map(Property::getValue)
                .toList();
        if (contentSpecificationId.getValue().size() != contentSpecificationIds.size()) {
            throw new TemplateException("DPP template must only contain contentSpecificationIds of type Property with datatype xs:string");
        }
        contentSpecificationIds.stream()
                .forEach(contentId -> {
                    Reference semanticId = ReferenceBuilder.global(contentId);
                    if (environment.getSubmodels().stream().noneMatch(submodel -> ReferenceHelper.equals(semanticId, submodel.getSemanticId()))) {
                        throw new TemplateException(String.format(
                                "DPP template does not contain submodel referenced in contentSpecificationIds (semanticId: %s)",
                                ReferenceHelper.asString(semanticId)));
                    }
                });
    }


    private OperationVariable[] createBatchDPPOperation(Submodel batch, OperationVariable[] input, OperationVariable[] inoutput) {
        if (Objects.isNull(input) || input.length == 0) {
            throw new IllegalArgumentException("missing input arguments (expected: 3, found: 0)");
        }
        Submodel process = getProcess(batch);
        //TODO: need to get batchID instead of batchNo
        getMandatoryProperty(Constants.BATCH_BATCH_NO_ID_SHORT, DataTypeDefXsd.STRING, batch.getSubmodelElements());
        Instant start = parseDateTime(getMandatoryProperty(Constants.BATCH_START_ID_SHORT, DataTypeDefXsd.DATE_TIME, batch.getSubmodelElements()).getValue());
        Instant end = parseDateTime(getMandatoryProperty(Constants.BATCH_END_ID_SHORT, DataTypeDefXsd.DATE_TIME, batch.getSubmodelElements()).getValue());
        double outputAmount = Double.parseDouble(getMandatoryProperty(Constants.BATCH_OUTPUT_AMOUNT_ID_SHORT, DataTypeDefXsd.DOUBLE, batch.getSubmodelElements()).getValue());
        String outputUnit = getMandatoryProperty(Constants.BATCH_OUTPUT_UNIT_ID_SHORT, DataTypeDefXsd.STRING, batch.getSubmodelElements()).getValue();
        Map<Reference, String> userProvidedPropertyValues = userProvidedPropertiesFromAas(
                getMandatoryElement(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT, input, DefaultSubmodelElementList.class));
        SubmodelElementList parameterUserProvidedProperty = getMandatoryElement(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT, inoutput, SubmodelElementList.class);
        try {
            Blob blobTemplate = SemanticIdPath.builder()
                    .semanticId(Constants.PROCESS_BATCH_DPP_TEMPLATE_SEMANTIC_ID)
                    .build()
                    .resolveUnique(process, Blob.class);
            Environment template = EnvironmentSerializationManager
                    .deserializerFor(DataFormat.forContentType(MediaType.parse(blobTemplate.getContentType())))
                    .read(new ByteArrayInputStream(blobTemplate.getValue()))
                    .getEnvironment();
            validateDPPTemplate(template);

            instantiateTemplate(process, batch, template, start, end, userProvidedPropertyValues);
            // TODO save into DPP repository
            save(template, serviceContext);
            String aasEndpoint = "";
            String dppEndpoint = "";
            // TODO set result AAS and DPP link after finish
            //            EnvironmentHelper.resolve(ReferenceBuilder.forSubmodel(batch.getId(), Constants.BATCH_BATCH_DPP_ID_SHORT), batch, Property.class)
            //                    .setValue(...);
            return new OperationVariable[] {
                    new DefaultOperationVariable.Builder()
                            .value(new DefaultProperty.Builder()
                                    .idShort(Constants.BATCH_CREATE_BATCH_DPP_AAS_ENDPOINT_ID_SHORT)
                                    .value(aasEndpoint)
                                    .build())
                            .build(),
                    new DefaultOperationVariable.Builder()
                            .value(new DefaultProperty.Builder()
                                    .idShort(Constants.BATCH_CREATE_BATCH_DPP_DPP_ENDPOINT_ID_SHORT)
                                    .value(dppEndpoint)
                                    .build())
                            .build()
            };
        }
        catch (MissingUserInputException e) {
            parameterUserProvidedProperty.setValue(userProvidedPropertiesAsAas(e.getUserProvidedProperties()));
            throw e;
        }
        catch (DeserializationException | AmbiguousElementException e) {
            // TODO hadle properly
            throw new TemplateException("...", e);
        }
    }


    private OperationVariable[] createProductDPPsOperation(Submodel batch, OperationVariable[] input, OperationVariable[] inoutput) {
        throw new UnsupportedOperationException("not implemented yet");
    }

}
