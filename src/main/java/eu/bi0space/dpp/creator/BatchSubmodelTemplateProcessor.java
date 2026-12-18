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
import de.fraunhofer.iosb.ilt.faaast.client.exception.ConnectivityException;
import de.fraunhofer.iosb.ilt.faaast.client.exception.StatusCodeException;
import de.fraunhofer.iosb.ilt.faaast.client.interfaces.AASRepositoryInterface;
import de.fraunhofer.iosb.ilt.faaast.client.interfaces.BaseInterface;
import de.fraunhofer.iosb.ilt.faaast.client.interfaces.ConceptDescriptionRepositoryInterface;
import de.fraunhofer.iosb.ilt.faaast.client.interfaces.SubmodelRepositoryInterface;
import de.fraunhofer.iosb.ilt.faaast.service.dataformat.DeserializationException;
import de.fraunhofer.iosb.ilt.faaast.service.dataformat.EnvironmentSerializationManager;
import de.fraunhofer.iosb.ilt.faaast.service.endpoint.http.HttpEndpoint;
import de.fraunhofer.iosb.ilt.faaast.service.model.IdShortPath;
import de.fraunhofer.iosb.ilt.faaast.service.model.Interface;
import de.fraunhofer.iosb.ilt.faaast.service.model.SemanticIdPath;
import de.fraunhofer.iosb.ilt.faaast.service.model.api.modifier.QueryModifier;
import de.fraunhofer.iosb.ilt.faaast.service.model.exception.PersistenceException;
import de.fraunhofer.iosb.ilt.faaast.service.model.exception.ResourceNotFoundException;
import de.fraunhofer.iosb.ilt.faaast.service.model.serialization.DataFormat;
import de.fraunhofer.iosb.ilt.faaast.service.util.EncodingHelper;
import de.fraunhofer.iosb.ilt.faaast.service.util.EnvironmentHelper;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceBuilder;
import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceHelper;
import eu.bi0space.aas.templating.context.scope.DppContext;
import eu.bi0space.aas.templating.context.scope.TemplateContext;
import eu.bi0space.dpp.creator.config.BatchTemplateProcessingConfig;
import eu.bi0space.dpp.creator.config.repository.AuthHeaderDPPRepositoryConfig;
import eu.bi0space.dpp.creator.config.repository.BasicAuthDPPRepositoryConfig;
import eu.bi0space.dpp.creator.config.repository.DPPRepositoryConfig;
import eu.bi0space.dpp.creator.config.repository.NoAuthDPPRepositoryConfig;
import eu.bi0space.template.processing.AbstractTemplatingSubmodelTemplateProcessor;
import eu.bi0space.template.processing.exception.MissingUserInputException;
import eu.bi0space.template.processing.exception.TemplateException;
import eu.bi0space.template.processing.model.LambdaConnectionOperationInfo;
import eu.bi0space.template.processing.model.OperationInfo;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import org.eclipse.digitaltwin.aas4j.v3.model.AssetAdministrationShell;
import org.eclipse.digitaltwin.aas4j.v3.model.Blob;
import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.Environment;
import org.eclipse.digitaltwin.aas4j.v3.model.KeyTypes;
import org.eclipse.digitaltwin.aas4j.v3.model.OperationVariable;
import org.eclipse.digitaltwin.aas4j.v3.model.Property;
import org.eclipse.digitaltwin.aas4j.v3.model.Reference;
import org.eclipse.digitaltwin.aas4j.v3.model.ReferenceElement;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementList;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultOperationVariable;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultProperty;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementCollection;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementList;


/**
 * Implementation of {@link de.fraunhofer.iosb.ilt.faaast.service.filestorage.FileStorage} for file system storage.
 */
public class BatchSubmodelTemplateProcessor extends AbstractTemplatingSubmodelTemplateProcessor<BatchTemplateProcessingConfig> {

    private static final String REGEX_AAS_ENDPOINT = String.format("^%s-[0-9]+\\.[0-9]+$", Interface.AAS.getName());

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
                Submodel submodel = serviceContext.getPersistence().getSubmodel(ReferenceHelper.findFirstKeyType(reference, KeyTypes.SUBMODEL), QueryModifier.MAXIMAL);
                if (ReferenceHelper.equals(Constants.SMT_PROCESS_SEMANTIC_ID, submodel.getSemanticId())) {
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
        SubmodelElementList contentSpecificationId;
        try {
            contentSpecificationId = SemanticIdPath.builder()
                    .semanticId(Constants.DPP_METADATA_CONTENT_SPECIFICATION_ID_SEMANTIC_ID)
                    .build()
                    .resolveUnique(dppMetadata, SubmodelElementList.class);
        }
        catch (IllegalArgumentException e) {
            throw new TemplateException(String.format("DPP template must contain exactly one %s list", Constants.DPP_METADATA_CONTENT_SPECIFICATION_ID_SEMANTIC_ID), e);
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
        if (contentSpecificationId.getValue().size() != contentSpecificationIds.size() || contentSpecificationIds.size() != 1) {
            throw new TemplateException("DPP template must only contain contentSpecificationIds of type Property with datatype xs:string");
        }
        contentSpecificationIds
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
        Submodel process = getProcess(batch);
        Instant start = parseDateTime(getMandatoryProperty(Constants.BATCH_START_ID_SHORT, DataTypeDefXsd.DATE_TIME, batch.getSubmodelElements()).getValue());
        Instant end = parseDateTime(getMandatoryProperty(Constants.BATCH_END_ID_SHORT, DataTypeDefXsd.DATE_TIME, batch.getSubmodelElements()).getValue());
        Map<Reference, String> userProvidedPropertyValues = userProvidedPropertiesFromAas(
                getOptionalElement(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT, Stream.of(input).map(OperationVariable::getValue).toList(),
                        DefaultSubmodelElementList.class)
                                .orElse(new DefaultSubmodelElementList()));
        SubmodelElementList parameterUserProvidedProperty = getOptionalElement(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT,
                Stream.of(inoutput).map(OperationVariable::getValue).toList(), SubmodelElementList.class).orElse(new DefaultSubmodelElementList());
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

            // identify dpp content submodel.
            // to do: later, DPPs will be composed of AAS + 1 metadata + n contents.
            List<Submodel> dppSubmodels = template.getSubmodels().stream()
                    .filter(x -> !ReferenceHelper.equals(Constants.DPP_METADATA_V1_SEMANTIC_ID, x.getSemanticId()))
                    .filter(x -> !ReferenceHelper.equals(Constants.DPP_METADATA_V2_SEMANTIC_ID, x.getSemanticId()))
                    .toList();
            if (dppSubmodels.size() != 1) {
                throw new TemplateException(String.format("dpp template must contain exactly one content submodel(actual: %d)", dppSubmodels.size()));
            }
            Submodel dpp = dppSubmodels.getFirst();

            TemplateContext dppContext = DppContext.builder()
                    .process(process)
                    .batch(batch)
                    .dpp(dpp)
                    .build();
            instantiateTemplate(dppContext, template, start, end, userProvidedPropertyValues);
            saveDpp(template);
            AssetAdministrationShell aas = template.getAssetAdministrationShells().getFirst();
            String aasEndpoint = getAasEndpoint(aas.getId());
            String dppEndpoint = getDppEndpoint(aas.getId(), aasEndpoint);
            EnvironmentHelper.resolve(ReferenceBuilder.forSubmodel(batch.getId(), Constants.BATCH_BATCH_DPP_ID_SHORT, Constants.BATCH_BATCH_DPP_AAS_ENDPOINT_ID_SHORT), batch,
                    ReferenceElement.class)
                    .setValue(ReferenceBuilder.global(aasEndpoint));
            EnvironmentHelper.resolve(ReferenceBuilder.forSubmodel(batch.getId(), Constants.BATCH_BATCH_DPP_ID_SHORT, Constants.BATCH_BATCH_DPP_DPP_ENDPOINT_ID_SHORT), batch,
                    ReferenceElement.class)
                    .setValue(ReferenceBuilder.global(dppEndpoint));
            serviceContext.getPersistence().save(batch);
            return new OperationVariable[] {
                    new DefaultOperationVariable.Builder()
                            .value(new DefaultProperty.Builder()
                                    .idShort(Constants.BATCH_CREATE_BATCH_DPP_AAS_ENDPOINT_ID_SHORT)
                                    .semanticId(Constants.BATCH_CREATE_BATCH_DPP_AAS_ENDPOINT_SEMANTIC_ID)
                                    .value(aasEndpoint)
                                    .build())
                            .build(),
                    new DefaultOperationVariable.Builder()
                            .value(new DefaultProperty.Builder()
                                    .idShort(Constants.BATCH_CREATE_BATCH_DPP_DPP_ENDPOINT_ID_SHORT)
                                    .semanticId(Constants.BATCH_CREATE_BATCH_DPP_DPP_ENDPOINT_SEMANTIC_ID)
                                    .value(dppEndpoint)
                                    .build())
                            .build()
            };
        }
        catch (MissingUserInputException e) {
            parameterUserProvidedProperty.setValue(userProvidedPropertiesAsAas(e.getUserProvidedProperties()));
            throw e;
        }
        catch (DeserializationException | ResourceNotFoundException | PersistenceException e) {
            throw new TemplateException("template instantiation failed", e);
        }
    }


    private OperationVariable[] createProductDPPsOperation(Submodel batch, OperationVariable[] input, OperationVariable[] inoutput) {
        if (Objects.isNull(input) || input.length == 0) {
            throw new IllegalArgumentException("missing input arguments (expected: 3, found: 0)");
        }
        Submodel process = getProcess(batch);
        Submodel batchDPP = getBatchDPP(batch);
        Instant start = parseDateTime(getMandatoryProperty(Constants.BATCH_START_ID_SHORT, DataTypeDefXsd.DATE_TIME, batch.getSubmodelElements()).getValue());
        Instant end = parseDateTime(getMandatoryProperty(Constants.BATCH_END_ID_SHORT, DataTypeDefXsd.DATE_TIME, batch.getSubmodelElements()).getValue());

        double outputAmount = Double.parseDouble(getMandatoryProperty(Constants.BATCH_OUTPUT_AMOUNT_ID_SHORT, DataTypeDefXsd.DOUBLE, batch.getSubmodelElements()).getValue());
        if (!isPositiveIntValue(outputAmount)) {
            throw new TemplateException(String.format("outputAmount of the Batch DT must be a positive integer (actual: %f)", outputAmount));
        }
        int amount = (int) outputAmount;
        Map<Reference, String> userProvidedPropertyValues = userProvidedPropertiesFromAas(
                getOptionalElement(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT, Stream.of(input).map(OperationVariable::getValue).toList(),
                        DefaultSubmodelElementList.class)
                                .orElse(new DefaultSubmodelElementList()));
        SubmodelElementList parameterUserProvidedProperty = getOptionalElement(Constants.CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT,
                Stream.of(inoutput).map(OperationVariable::getValue).toList(), SubmodelElementList.class).orElse(new DefaultSubmodelElementList());
        Environment template;
        try {
            Blob blobTemplate = SemanticIdPath.builder()
                    .semanticId(Constants.PROCESS_PRODUCT_DPP_TEMPLATE_SEMANTIC_ID)
                    .build()
                    .resolveUnique(process, Blob.class);
            template = EnvironmentSerializationManager
                    .deserializerFor(DataFormat.forContentType(MediaType.parse(blobTemplate.getContentType())))
                    .read(new ByteArrayInputStream(blobTemplate.getValue()))
                    .getEnvironment();
            validateDPPTemplate(template);
        }
        catch (DeserializationException e) {
            throw new TemplateException("failed to load Product DPP template", e);
        }
        Map<String, String> newEndpoints = new HashMap<>();
        for (int i = 1; i <= amount; i++) {
            try {
                TemplateContext dppContext = DppContext.builder()
                        .process(process)
                        .batch(batch)
                        .dpp(batchDPP)
                        .build();
                instantiateTemplate(dppContext, template, start, end, userProvidedPropertyValues);
                saveDpp(template);
                AssetAdministrationShell aas = template.getAssetAdministrationShells().getFirst();
                String aasEndpoint = getAasEndpoint(aas.getId());
                String dppEndpoint = getDppEndpoint(aas.getId(), aasEndpoint);
                newEndpoints.put(aasEndpoint, dppEndpoint);
            }
            catch (MissingUserInputException e) {
                parameterUserProvidedProperty.setValue(userProvidedPropertiesAsAas(e.getUserProvidedProperties()));
                throw e;
            }
        }
        try {
            EnvironmentHelper.resolve(ReferenceBuilder.forSubmodel(batch.getId(), Constants.BATCH_PRODUCT_DPPS_ID_SHORT), batch, SubmodelElementList.class)
                    .setValue(newEndpoints.entrySet().stream()
                            .map(x -> new DefaultSubmodelElementCollection.Builder()
                                    .semanticId(Constants.BATCH_PRODUCT_DPPS_ENDPOINT_SEMANTIC_ID)
                                    .value(new DefaultProperty.Builder()
                                            .idShort(Constants.BATCH_PRODUCT_DPPS_ENDPOINTS_AAS_ENDPOINT_ID_SHORT)
                                            .semanticId(Constants.BATCH_PRODUCT_DPPS_AAS_ENDPOINT_SEMANTIC_ID)
                                            .value(x.getKey())
                                            .build())
                                    .value(new DefaultProperty.Builder()
                                            .idShort(Constants.BATCH_PRODUCT_DPPS_ENDPOINTS_DPP_ENDPOINT_ID_SHORT)
                                            .semanticId(Constants.BATCH_PRODUCT_DPPS_DPP_ENDPOINT_SEMANTIC_ID)
                                            .value(x.getValue())
                                            .build())
                                    .build())
                            .map(SubmodelElement.class::cast)
                            .toList());
            serviceContext.getPersistence().save(batch);
        }
        catch (ResourceNotFoundException | PersistenceException e) {
            throw new TemplateException("template instantiation failed", e);
        }
        return new OperationVariable[] {
                new DefaultOperationVariable.Builder()
                        .value(new DefaultSubmodelElementList.Builder()
                                .semanticId(Constants.BATCH_CREATE_PRODUCT_DPPS_ENDPOINTS_SEMANTIC_ID)
                                .idShort(Constants.BATCH_PRODUCT_DPPS_ENDPOINTS_ID_SHORT)
                                .value(newEndpoints.entrySet().stream()
                                        .map(x -> new DefaultSubmodelElementCollection.Builder()
                                                .semanticId(Constants.BATCH_CREATE_PRODUCT_DPPS_ENDPOINTS_ENDPOINT_SEMANTIC_ID)
                                                .value(new DefaultProperty.Builder()
                                                        .idShort(Constants.BATCH_CREATE_PRODUCT_DPPS_ENDPOINTS_AAS_ENDPOINT_ID_SHORT)
                                                        .semanticId(Constants.BATCH_CREATE_PRODUCT_DPPS_ENDPOINTS_AAS_ENDPOINT_SEMANTIC_ID)
                                                        .value(x.getKey())
                                                        .build())
                                                .value(new DefaultProperty.Builder()
                                                        .idShort(Constants.BATCH_CREATE_PRODUCT_DPPS_ENDPOINTS_DPP_ENDPOINT_ID_SHORT)
                                                        .semanticId(Constants.BATCH_CREATE_PRODUCT_DPPS_ENDPOINTS_DPP_ENDPOINT_SEMANTIC_ID)
                                                        .value(x.getValue())
                                                        .build())
                                                .build())
                                        .map(SubmodelElement.class::cast)
                                        .toList())
                                .build())
                        .build()
        };
    }


    /**
     * Saves the given DPP environment at the DPP repository if one is configured, at the local persistence otherwise.
     */
    private void saveDpp(Environment template) {
        if (Objects.nonNull(config.getDppRepositoryConfig())) {
            saveToDppRepository(template);
        }
        else {
            save(template, serviceContext);
        }
    }


    /**
     * Loads the given DPP environment from the DPP repository if one is configured, from the local persistence otherwise.
     */
    private Submodel getBatchDPP(Submodel batch) {
        try {
            Reference dppReference = EnvironmentHelper.resolve(ReferenceBuilder.forSubmodel(batch.getId(), Constants.BATCH_BATCH_DPP_ID_SHORT), batch, ReferenceElement.class)
                    .getValue();

            if (dppReference.getKeys().getFirst().getType() == KeyTypes.GLOBAL_REFERENCE) {
                return loadFromRepository(Arrays.stream(dppReference.getKeys().getFirst().getValue().split("/")).toList().getLast());
            }

            return EnvironmentHelper.resolve(dppReference, serviceContext.getPersistence().getEnvironment(), Submodel.class);
        }
        catch (ResourceNotFoundException | PersistenceException e) {
            throw new TemplateException("Failed to find batch DPP", e);
        }
    }


    // TODO this should return environment in the future
    private Submodel loadFromRepository(String dppId) {
        final String errorMessage = String.format("failed to load dpp %s from DPP repository %s", dppId, config.getDppRepositoryConfig().url());
        try {

            AASRepositoryInterface aasRepository = decorate(new AASRepositoryInterface.Builder(), config.getDppRepositoryConfig()).build();
            SubmodelRepositoryInterface submodelRepository = decorate(new SubmodelRepositoryInterface.Builder(), config.getDppRepositoryConfig()).build();

            AssetAdministrationShell shell = aasRepository.getAll().stream()
                    .filter(aas -> Objects.equals(aas.getId(), dppId))
                    .findFirst()
                    .orElseThrow();

            var submodels = submodelRepository.getAll().stream()
                    .filter(sm -> shell.getSubmodels().stream().anyMatch(ref -> ReferenceHelper.equals(ref, ReferenceBuilder.forSubmodel(sm))))
                    .toList();

            return submodels.stream()
                    .filter(x -> !ReferenceHelper.equals(Constants.DPP_METADATA_V1_SEMANTIC_ID, x.getSemanticId()))
                    .filter(x -> !ReferenceHelper.equals(Constants.DPP_METADATA_V2_SEMANTIC_ID, x.getSemanticId()))
                    .findFirst()
                    .orElseThrow();
        }
        catch (ConnectivityException | StatusCodeException | URISyntaxException e) {
            throw new TemplateException(errorMessage, e);
        }
    }


    private void saveToDppRepository(Environment environment) {
        final String errorMessage = "failed to save template in DPP repository";
        try {
            AASRepositoryInterface aasRepository = decorate(new AASRepositoryInterface.Builder(), config.getDppRepositoryConfig()).build();
            for (var aas: environment.getAssetAdministrationShells()) {
                try {
                    aasRepository.post(aas);
                }
                catch (ConnectivityException | StatusCodeException e) {
                    throw new TemplateException(errorMessage, e);
                }
            }
            SubmodelRepositoryInterface submodelRepository = decorate(new SubmodelRepositoryInterface.Builder(), config.getDppRepositoryConfig()).build();
            for (var submodel: environment.getSubmodels()) {
                try {
                    submodelRepository.post(submodel);
                }
                catch (ConnectivityException | StatusCodeException e) {
                    throw new TemplateException(errorMessage, e);
                }
            }
            ConceptDescriptionRepositoryInterface conceptDescriptionRepository = decorate(new ConceptDescriptionRepositoryInterface.Builder(),
                    config.getDppRepositoryConfig()).build();
            for (var conceptDescription: environment.getConceptDescriptions()) {
                try {
                    conceptDescriptionRepository.post(conceptDescription);
                }
                catch (ConnectivityException | StatusCodeException e) {
                    throw new TemplateException(errorMessage, e);
                }
            }
        }
        catch (URISyntaxException e) {
            throw new TemplateException(errorMessage, e);
        }
    }


    private <T extends BaseInterface.AbstractBuilder> T decorate(T builder, DPPRepositoryConfig config) throws URISyntaxException {
        switch (config) {
            case BasicAuthDPPRepositoryConfig b -> builder.useBasicAuthentication(b.username(), b.password());
            case AuthHeaderDPPRepositoryConfig a -> builder.authenticationHeaderProvider(a::header);
            case NoAuthDPPRepositoryConfig ignored -> {
            }
            default -> throw new IllegalStateException("Unexpected value: " + config);
        }
        builder.endpoint(new URI(config.url()));
        return builder;
    }


    private String getAasEndpoint(String aasId) {
        if (Objects.isNull(config.getDppRepositoryConfig())) {
            return serviceContext.getEndpoints().stream()
                    .filter(HttpEndpoint.class::isInstance)
                    .map(HttpEndpoint.class::cast)
                    .findFirst()
                    .orElseThrow(() -> new RuntimeException("No HTTP endpoint found"))
                    .getAasEndpointInformation(aasId)
                    .stream()
                    .filter(x -> x.get_interface().matches(REGEX_AAS_ENDPOINT))
                    .findFirst()
                    .orElseThrow(() -> new RuntimeException(String.format("No endpoint information for interface %s found", Interface.AAS.getName())))
                    .getProtocolInformation()
                    .getHref();
        }
        return config.getDppRepositoryConfig().url() + "/shells/" + EncodingHelper.base64UrlEncode(aasId);
    }


    private String getDppEndpoint(String aasId, String aasEndpoint) {
        // See also: ReadDppByIdRequestMapper.java:33 (the id of a DPP is the base64url-encoded id of its AAS)
        String encodedId = EncodingHelper.base64UrlEncode(aasId);
        if (Objects.isNull(config.getDppRepositoryConfig())) {
            return aasEndpoint.replaceAll("/shells/[^/]*$", String.format("/v1/dpps/%s", encodedId));
        }
        return config.getDppRepositoryConfig().url() + "/v1/dpps/" + encodedId;
    }


    private static boolean isPositiveIntValue(double d) {
        return Double.isFinite(d)
                && d > 0.0
                && d == Math.rint(d)
                && d <= Integer.MAX_VALUE;
    }
}
