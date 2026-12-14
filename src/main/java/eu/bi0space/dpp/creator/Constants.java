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

import de.fraunhofer.iosb.ilt.faaast.service.util.ReferenceBuilder;
import org.eclipse.digitaltwin.aas4j.v3.model.Reference;


/**
 * Constants for SMT Simulation Processor.
 */
public class Constants extends eu.bi0space.template.processing.Constants {

    private static final String VERSION_SUFFIX = "";

    public static Reference build(String path) {
        return ReferenceBuilder.global(String.format("https://bi0space.com/aas%s%s", path, VERSION_SUFFIX));
    }

    // Arguments for user-provided properties as part of Create... operations
    public static final String CREATE_ARGUMENT_USER_PROVIDED_PROPERTIES_ID_SHORT = "UserProvidedProperties";

    private static Reference smtProcessDT(String path) {
        return build("/smt/Process" + path);
    }

    // SMT Process
    public static final Reference SMT_PROCESS_SEMANTIC_ID = smtProcessDT("");
    public static final Reference PROCESS_BATCH_DPP_TEMPLATE_SEMANTIC_ID = smtProcessDT("/BatchDPPTemplate");
    public static final Reference PROCESS_PRODUCT_DPP_TEMPLATE_SEMANTIC_ID = smtProcessDT("/ProductDPPTemplate");

    // SMT Batch
    private static Reference smtBatchDT(String path) {
        return build("/smt/Batch" + path);
    }

    public static final Reference SMT_BATCH_SEMANTIC_ID = smtBatchDT("");
    public static final Reference BATCH_PRODUCT_DPPS_ENDPOINT_SEMANTIC_ID = smtBatchDT("/ProductDPPs/Endpoint");
    public static final Reference BATCH_PRODUCT_DPPS_AAS_ENDPOINT_SEMANTIC_ID = smtBatchDT("/ProductDPPs/AASEndpoint");
    public static final Reference BATCH_PRODUCT_DPPS_DPP_ENDPOINT_SEMANTIC_ID = smtBatchDT("/ProductDPPs/DPPEndpoint");
    public static final Reference BATCH_CREATE_BATCH_DPP_AAS_ENDPOINT_SEMANTIC_ID = smtBatchDT("/CreateBatchDPP/AASEndpoint");
    public static final Reference BATCH_CREATE_BATCH_DPP_DPP_ENDPOINT_SEMANTIC_ID = smtBatchDT("/CreateBatchDPP/DPPEndpoint");
    public static final Reference BATCH_CREATE_PRODUCT_DPPS_ENDPOINTS_SEMANTIC_ID = smtBatchDT("/CreateProductDPPs/Endpoints");
    public static final Reference BATCH_CREATE_PRODUCT_DPPS_ENDPOINTS_ENDPOINT_SEMANTIC_ID = smtBatchDT("/CreateProductDPPs/Endpoints/Endpoint");
    public static final Reference BATCH_CREATE_PRODUCT_DPPS_ENDPOINTS_AAS_ENDPOINT_SEMANTIC_ID = smtBatchDT("/CreateProductDPPs/Endpoints/AASEndpoint");
    public static final Reference BATCH_CREATE_PRODUCT_DPPS_ENDPOINTS_DPP_ENDPOINT_SEMANTIC_ID = smtBatchDT("/CreateProductDPPs/Endpoints/DPPEndpoint");

    public static final String BATCH_START_ID_SHORT = "Start";
    public static final String BATCH_END_ID_SHORT = "End";
    public static final String BATCH_OUTPUT_AMOUNT_ID_SHORT = "OutputAmount";
    public static final String BATCH_BATCH_DPP_ID_SHORT = "BatchDPP";
    public static final String BATCH_PRODUCT_DPPS_ID_SHORT = "ProductDPPs";
    public static final String BATCH_PRODUCT_DPPS_ENDPOINTS_ID_SHORT = "Endpoints";
    public static final String BATCH_PRODUCT_DPPS_ENDPOINTS_AAS_ENDPOINT_ID_SHORT = "AASEndpoints";
    public static final String BATCH_PRODUCT_DPPS_ENDPOINTS_DPP_ENDPOINT_ID_SHORT = "DPPEndpoints";

    public static final String BATCH_CREATE_BATCH_DPP_ID_SHORT = "CreateBatchDPP";
    public static final String BATCH_CREATE_BATCH_DPP_AAS_ENDPOINT_ID_SHORT = "AASEndpoint";
    public static final String BATCH_CREATE_BATCH_DPP_DPP_ENDPOINT_ID_SHORT = "DPPEndpoint";

    public static final String BATCH_CREATE_PRODUCT_DPPS_ID_SHORT = "CreateProductDPPs";
    public static final String BATCH_CREATE_PRODUCT_DPPS_ENDPOINTS_AAS_ENDPOINT_ID_SHORT = "AASEndpoint";
    public static final String BATCH_CREATE_PRODUCT_DPPS_ENDPOINTS_DPP_ENDPOINT_ID_SHORT = "DPPEndpoint";

    // SMT DPP Metadata
    public static final Reference DPP_METADATA_V1_SEMANTIC_ID = ReferenceBuilder.global("https://admin-shell.io/idta/cds/dppMetadata/1");
    public static final Reference DPP_METADATA_V2_SEMANTIC_ID = ReferenceBuilder.global("https://admin-shell.io/idta/cds/dppMetadata/2");
    public static final Reference DPP_METADATA_CONTENT_SPECIFICATION_ID_SEMANTIC_ID = ReferenceBuilder.global("https://admin-shell.io/idta/cds/contentSpecificationId/1");

    public static final String DPP_METADATA_CONTENT_SPECIFICATION_ID_ID_SHORT = "contentSpecificationId";
}
