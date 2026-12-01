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
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;


public class SubmodelElementHelper {
    private SubmodelElementHelper() {}


    public static SubmodelElement withIdShort(SubmodelElement submodelElement, String idShort) {
        var copy = DeepCopyHelper.deepCopy(submodelElement);
        copy.setIdShort(idShort);
        return copy;
    }
}
