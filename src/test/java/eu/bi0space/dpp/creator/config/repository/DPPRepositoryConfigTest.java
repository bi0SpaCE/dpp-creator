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
package eu.bi0space.dpp.creator.config.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.ValueInstantiationException;
import java.util.List;
import org.junit.Test;


/**
 * Verifies that a {@link DPPRepositoryConfig} is deserialized by deducing the concrete subtype from the fields
 * present in the JSON (Jackson polymorphic type deduction) and falls back to the default implementation
 * {@link NoAuthDPPRepositoryConfig} if no subtype matches.
 */
public class DPPRepositoryConfigTest {

    private static final String URL = "https://example.com/dpp";
    private static final String USERNAME = "user";
    private static final String PASSWORD = "secret";
    private static final String HEADER = "Bearer secret-token";

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    public void testNoAuthDeductedFromUrlOnly() throws Exception {
        DPPRepositoryConfig config = deserialize("{\"url\": \"" + URL + "\"}");

        assertEquals(NoAuthDPPRepositoryConfig.class, config.getClass());
        assertEquals(URL, config.url());
    }


    @Test
    public void testBasicAuthDeductedFromCredentials() throws Exception {
        DPPRepositoryConfig config = deserialize(
                "{\"password\": \"" + PASSWORD + "\", \"url\": \"" + URL + "\", \"username\": \"" + USERNAME + "\"}");

        assertEquals(BasicAuthDPPRepositoryConfig.class, config.getClass());
        BasicAuthDPPRepositoryConfig basicAuth = (BasicAuthDPPRepositoryConfig) config;
        assertEquals(URL, basicAuth.url());
        assertEquals(USERNAME, basicAuth.username());
        assertEquals(PASSWORD, basicAuth.password());
    }


    @Test
    public void testAuthHeaderDeductedFromHeader() throws Exception {
        DPPRepositoryConfig config = deserialize("{\"url\": \"" + URL + "\", \"header\": \"" + HEADER + "\"}");

        assertEquals(AuthHeaderDPPRepositoryConfig.class, config.getClass());
        AuthHeaderDPPRepositoryConfig authHeader = (AuthHeaderDPPRepositoryConfig) config;
        assertEquals(URL, authHeader.url());
        assertEquals(HEADER, authHeader.header());
    }


    @Test
    public void testAuthHeaderDeductedFromNullHeader() throws Exception {
        DPPRepositoryConfig config = deserialize("{\"url\": \"" + URL + "\", \"header\": null}");

        assertEquals(AuthHeaderDPPRepositoryConfig.class, config.getClass());
        assertEquals(URL, config.url());
        assertNull(((AuthHeaderDPPRepositoryConfig) config).header());
    }


    @Test
    public void testBasicAuthDeductedFromPartialCredentials() throws Exception {
        DPPRepositoryConfig config = deserialize("{\"url\": \"" + URL + "\", \"username\": \"" + USERNAME + "\"}");

        assertEquals(BasicAuthDPPRepositoryConfig.class, config.getClass());
        BasicAuthDPPRepositoryConfig basicAuth = (BasicAuthDPPRepositoryConfig) config;
        assertEquals(URL, basicAuth.url());
        assertEquals(USERNAME, basicAuth.username());
        assertNull(basicAuth.password());
    }


    @Test
    public void testSerializationRoundTrip() throws Exception {
        List<DPPRepositoryConfig> configs = List.of(
                new NoAuthDPPRepositoryConfig(URL),
                new BasicAuthDPPRepositoryConfig(URL, USERNAME, PASSWORD),
                new AuthHeaderDPPRepositoryConfig(URL, HEADER));

        for (DPPRepositoryConfig expected: configs) {
            DPPRepositoryConfig actual = deserialize(mapper.writeValueAsString(expected));

            assertEquals(expected.getClass(), actual.getClass());
            assertEquals(expected, actual);
        }
    }


    @Test
    public void testFallbackToNoAuthWhenNoSubtypeMatches() throws Exception {
        try {
            mapper.readValue("{}", DPPRepositoryConfig.class);
            fail("the no-auth config used as default implementation requires a url");
        }
        catch (ValueInstantiationException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(NoAuthDPPRepositoryConfig.class.getName()));
        }
    }


    private DPPRepositoryConfig deserialize(String json) throws Exception {
        return mapper.readValue(json, DPPRepositoryConfig.class);
    }
}
