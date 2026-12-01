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
package eu.bi0space.template.processing.fixture.faaast;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.fraunhofer.iosb.ilt.faaast.service.ServiceContext;
import de.fraunhofer.iosb.ilt.faaast.service.assetconnection.AssetConnectionManager;
import de.fraunhofer.iosb.ilt.faaast.service.config.CoreConfig;
import de.fraunhofer.iosb.ilt.faaast.service.endpoint.http.HttpEndpoint;
import de.fraunhofer.iosb.ilt.faaast.service.endpoint.http.HttpEndpointConfig;
import de.fraunhofer.iosb.ilt.faaast.service.exception.ConfigurationException;
import de.fraunhofer.iosb.ilt.faaast.service.exception.EndpointException;
import de.fraunhofer.iosb.ilt.faaast.service.util.PortHelper;
import eu.bi0space.template.processing.fixture.faaast.persistence.PersistenceListener;
import java.util.List;


public class ServiceContextFixture {

    public static ServiceContext get(PersistenceListener persistenceListener) throws ConfigurationException, EndpointException {
        ServiceContext serviceContextMock = mock();
        when(serviceContextMock.getPersistence()).thenReturn(persistenceListener);

        AssetConnectionManager assetConnectionManager = new AssetConnectionManager(CoreConfig.DEFAULT, List.of(), mock());
        when(serviceContextMock.getAssetConnectionManager()).thenReturn(assetConnectionManager);

        when(serviceContextMock.getEndpoints()).thenReturn(List.of(prepareHttpEndpoint(serviceContextMock)));

        return serviceContextMock;
    }


    private static HttpEndpoint prepareHttpEndpoint(ServiceContext serviceContext) throws EndpointException {
        HttpEndpoint httpEndpoint = new HttpEndpoint();
        httpEndpoint.init(CoreConfig.DEFAULT, HttpEndpointConfig.builder().port(PortHelper.findFreePort()).ssl(false).sni(false).build(), serviceContext);
        httpEndpoint.start();
        return httpEndpoint;
    }
}
