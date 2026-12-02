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

import de.fraunhofer.iosb.ilt.faaast.service.model.serialization.DataFormat;
import eu.bi0space.template.processing.Constants;
import java.util.Arrays;
import org.eclipse.digitaltwin.aas4j.v3.model.Blob;
import org.eclipse.digitaltwin.aas4j.v3.model.Reference;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementCollection;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultBlob;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodel;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementCollection;


public class ProcessDT extends AasFixture {

    public static Submodel processDT(byte[] batchTemplate, byte[] dppTemplate) {
        return new DefaultSubmodel.Builder()
                .id(randomIdShort())
                .semanticId(Constants.SMT_PROCESS_SEMANTIC_ID)
                .description(englishLangString("My test process DT"))
                .submodelElements(template(Constants.PROCESS_BATCH_DT_TEMPLATE_SEMANTIC_ID, batchTemplate))
                .submodelElements(template(Constants.PROCESS_BATCH_DPP_TEMPLATE_SEMANTIC_ID, dppTemplate))
                .submodelElements(services(Constants.PROCESS_CREATE_BATCH_DT_ID_SHORT, Constants.SERVICE_SCES_ID_SHORT))
                .build();
    }


    private static Blob template(Reference semanticId, byte[] value) {
        return new DefaultBlob.Builder()
                .idShort(randomIdShort())
                .semanticId(semanticId)
                .contentType(DataFormat.AASX.getContentType().toString())
                .value(value)
                .build();
    }


    private static SubmodelElementCollection services(String... serviceIdShorts) {
        return new DefaultSubmodelElementCollection.Builder()
                .idShort(randomIdShort())
                .semanticId(Constants.PROCESS_SERVICES_SEMANTIC_ID)
                .value(Arrays.stream(serviceIdShorts)
                        .map(AasFixture::emptyOperation)
                        .toList())
                .build();
    }
}
