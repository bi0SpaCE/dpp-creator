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

import static org.junit.Assert.assertTrue;

import de.fraunhofer.iosb.ilt.faaast.service.dataformat.SerializationException;
import de.fraunhofer.iosb.ilt.faaast.service.dataformat.json.JsonApiSerializer;
import de.fraunhofer.iosb.ilt.faaast.service.model.api.modifier.OutputModifier;
import de.fraunhofer.iosb.ilt.faaast.service.model.exception.UnsupportedModifierException;
import eu.bi0space.template.processing.fixture.server.http.HttpServerFixture;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultAssetAdministrationShell;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodel;


/**
 * Stub of the HTTP API of a DPP repository (a FA³ST service): accepts the POSTs the SMT processor sends the parts
 * of a DPP to and records them so tests can assert what was created.
 */
public class DPPRepositoryFixture extends HttpServerFixture {

    /**
     * Stubs the repository endpoints the processor POSTs the parts of a DPP to, i.e. the DPP AAS ({@code POST
     * /shells}) and each of its submodels ({@code POST /submodels}). The FA³ST client requires a 201 response whose
     * body parses as the created element.
     */
    @Override
    protected void configureEndpoints() {
        stub("POST", "/shells", 201, "application/json", json(new DefaultAssetAdministrationShell.Builder()
                .id("stub-shell")
                .build()));
        stub("POST", "/submodels", 201, "application/json", json(new DefaultSubmodel.Builder()
                .id("stub-submodel")
                .build()));
    }


    /**
     * Verifies that the DPP AAS with the given id was created at the repository.
     *
     * @param shellId the expected id of the created AAS
     */
    public void assertShellCreated(String shellId) {
        assertCreated("/shells", shellId);
    }


    /**
     * Verifies that the submodel with the given id was created at the repository.
     *
     * @param submodelId the expected id of the created submodel
     */
    public void assertSubmodelCreated(String submodelId) {
        assertCreated("/submodels", submodelId);
    }


    private void assertCreated(String path, String id) {
        List<Request> posts = requests().stream()
                .filter(request -> Objects.equals("POST", request.method()))
                .filter(request -> Objects.equals(path, request.path()))
                .toList();
        assertTrue(String.format("no element with id '%s' was POSTed to %s (received:%n%s)",
                id,
                path,
                posts.stream().map(Request::toString).collect(Collectors.joining("\n"))),
                posts.stream().anyMatch(request -> request.body().contains(id)));
    }


    private static String json(Object entity) {
        try {
            return new JsonApiSerializer().write(entity, new OutputModifier.Builder().build());
        }
        catch (SerializationException | UnsupportedModifierException e) {
            throw new IllegalStateException("failed to stub the created entity", e);
        }
    }
}
