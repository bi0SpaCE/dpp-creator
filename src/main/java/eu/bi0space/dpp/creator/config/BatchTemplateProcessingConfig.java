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
package eu.bi0space.dpp.creator.config;

import eu.bi0space.dpp.creator.BatchSubmodelTemplateProcessor;
import eu.bi0space.dpp.creator.config.repository.DPPRepositoryConfig;
import eu.bi0space.template.processing.config.AbstractTemplateProcessingConfig;

import java.util.Objects;


/**
 * Configuration class for {@link BatchTemplateProcessingConfig}.
 */
public class BatchTemplateProcessingConfig extends AbstractTemplateProcessingConfig<BatchSubmodelTemplateProcessor> {

    private DPPRepositoryConfig dppRepositoryConfig;

    public DPPRepositoryConfig getDppRepositoryConfig() {
        return dppRepositoryConfig;
    }


    public void setDppRepositoryConfig(DPPRepositoryConfig dppRepositoryConfig) {
        this.dppRepositoryConfig = dppRepositoryConfig;
    }


    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        BatchTemplateProcessingConfig other = (BatchTemplateProcessingConfig) o;
        return Objects.equals(dppRepositoryConfig, other.dppRepositoryConfig);
    }


    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), dppRepositoryConfig);
    }


    public static Builder builder() {
        return new Builder();
    }

    public static class Builder extends AbstractBuilder<BatchSubmodelTemplateProcessor, BatchTemplateProcessingConfig, Builder> {

        private Builder() {}


        @Override
        protected BatchTemplateProcessingConfig newBuildingInstance() {
            return new BatchTemplateProcessingConfig();
        }


        @Override
        protected Builder getSelf() {
            return this;
        }


        public Builder dppRepositoryConfig(DPPRepositoryConfig dppRepositoryConfig) {
            getBuildingInstance().setDppRepositoryConfig(dppRepositoryConfig);
            return getSelf();
        }

    }
}
