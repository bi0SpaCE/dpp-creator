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
package eu.bi0space.template.processing.helper;

import static java.util.Optional.ofNullable;

import eu.bi0space.template.processing.Constants;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.eclipse.digitaltwin.aas4j.v3.model.Qualifiable;
import org.eclipse.digitaltwin.aas4j.v3.model.Qualifier;
import org.eclipse.digitaltwin.aas4j.v3.model.QualifierKind;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElementList;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultProperty;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultQualifier;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementList;


public class ExpressionHelper {

    private ExpressionHelper() {

    }


    /**
     * Return a reference expression.
     *
     * @param context The context
     * @param idShortPath IdShortPath to referenced element
     * @return expression
     */
    public static String reference(String context, List<String> idShortPath) {
        return reference(context, idShortPath, null);
    }


    /**
     * Return a reference expression.
     *
     * @param context The context
     * @param idShortPath IdShortPath to referenced element
     * @param attribute Attribute referenced element (optional)
     * @return expression
     */
    public static String reference(String context, List<String> idShortPath, String attribute) {
        return String.format("${%s%s%s}",
                context,
                ofNullable(idShortPath).map(path -> String.join(".", path)).map(":"::concat).orElse(""),
                ofNullable(attribute).map("#"::concat).orElse(""));
    }


    /**
     * Return a service call expression.
     *
     * @param serviceName Name of service
     * @return expression
     */
    public static String serviceCall(String serviceName) {
        return serviceCall(serviceName, null, null);
    }


    /**
     * Return a service call expression.
     *
     * @param serviceName Name of service
     * @param arguments Arguments to service
     * @return expression
     */
    public static String serviceCall(String serviceName, Map<String, String> arguments) {
        return serviceCall(serviceName, arguments, null);
    }


    /**
     * Return a service call expression.
     *
     * @param serviceName Name of service
     * @param arguments Arguments to service
     * @param idShortPath IdShortPath of service result
     * @return expression
     */
    public static String serviceCall(String serviceName, Map<String, String> arguments, List<String> idShortPath) {
        return serviceCall(serviceName, arguments, idShortPath, null);
    }


    /**
     * Return a service call expression.
     *
     * @param serviceName Name of service
     * @param arguments Arguments to service
     * @param idShortPath IdShortPath of service result
     * @param attribute Attribute of service result's idShortPath (optional)
     * @return expression
     */
    public static String serviceCall(String serviceName, Map<String, String> arguments, List<String> idShortPath,
                                     String attribute) {
        String argumentsParsed = String.join(",",
                ofNullable(arguments).orElse(Map.of()).entrySet().stream().map(entry -> String.format("%s='%s'", entry.getKey(), entry.getValue())).toList());
        return String.format("${service:%s(%s)%s%s}", serviceName, argumentsParsed, ofNullable(idShortPath).map(path -> String.join(".", path)).map(":"::concat).orElse(
                ""),
                ofNullable(attribute).map("#"::concat).orElse(
                        ""));
    }


    /**
     * Create a property and wrap it in an expression.
     *
     * @param idShort idShort of the property to create and wrap
     * @param targetField Where the service response should be stored
     * @param expression the expression
     * @return Wrapped property
     */
    public static SubmodelElement expression(String idShort, String targetField, String expression) {
        return attachQualifier(new DefaultProperty.Builder().idShort(idShort).build(), targetField, expression);
    }


    /**
     * Create a property and wrap it in an expression.
     *
     * @param idShort idShort of the property to create and wrap
     * @param targetField Where the service response should be stored
     * @param expression the expression
     * @return Wrapped property
     */
    public static SubmodelElementList expressionAsList(String idShort, String targetField, String expression) {
        return attachQualifier(new DefaultSubmodelElementList.Builder().idShort(idShort).build(), targetField, expression);
    }


    private static <T extends Qualifiable> T attachQualifier(T qualifiable, String type, String value) {
        List<Qualifier> qualifiers = ofNullable(qualifiable.getQualifiers()).orElse(new ArrayList<>());
        qualifiers.add(new DefaultQualifier.Builder()
                .semanticId(Constants.QUALIFIER_TEMPLATE_EXPRESSION_SEMANTIC_ID)
                .kind(QualifierKind.VALUE_QUALIFIER)
                .type(type)
                .value(value)
                .build());
        qualifiable.setQualifiers(qualifiers);

        return qualifiable;
    }
}
