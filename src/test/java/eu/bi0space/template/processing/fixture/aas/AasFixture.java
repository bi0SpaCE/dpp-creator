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

import java.util.UUID;
import org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd;
import org.eclipse.digitaltwin.aas4j.v3.model.LangStringNameType;
import org.eclipse.digitaltwin.aas4j.v3.model.LangStringTextType;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultLangStringNameType;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultLangStringTextType;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultOperation;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultProperty;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementList;


public class AasFixture {

    protected static LangStringTextType englishLangString(String text) {
        return langString("en", text);
    }


    public static LangStringNameType name(String language, String text) {
        return new DefaultLangStringNameType.Builder().text(text).language(language).build();
    }


    public static LangStringTextType langString(String language, String text) {
        return new DefaultLangStringTextType.Builder().text(text).language(language).build();
    }


    public static String randomIdShort() {
        // Append character to make it valid id short
        return "a" + UUID.randomUUID().toString().replace("-", "_");
    }


    protected static SubmodelElement emptyProperty(String idShort) {
        return property(idShort, null);
    }


    protected static SubmodelElement emptyList(String idShort) {
        return new DefaultSubmodelElementList.Builder().idShort(idShort).build();
    }


    protected static SubmodelElement emptyOperation(String idShort) {
        return new DefaultOperation.Builder().idShort(idShort).build();
    }


    protected static SubmodelElement property(String idShort, String value) {
        return new DefaultProperty.Builder().idShort(idShort).value(value).build();
    }


    protected static SubmodelElement property(String idShort, String value, DataTypeDefXsd valueType) {
        return new DefaultProperty.Builder().idShort(idShort).value(value).valueType(valueType).build();
    }

}
