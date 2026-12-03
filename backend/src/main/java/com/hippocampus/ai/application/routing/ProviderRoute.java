package com.hippocampus.ai.application.routing;

import java.util.Objects;
import java.util.Optional;

public record ProviderRoute(Target primary, Optional<Target> fallback) {

    public ProviderRoute {
        Objects.requireNonNull(primary, "primary must not be null");
        Objects.requireNonNull(fallback, "fallback must not be null");
        if (fallback.filter(target -> target.providerId() == primary.providerId()).isPresent()) {
            throw new IllegalArgumentException("fallback must use an alternate provider");
        }
        if (fallback.filter(target -> !target.multimodalContract().equals(primary.multimodalContract())).isPresent()) {
            throw new IllegalArgumentException("fallback must preserve the multimodal contract");
        }
    }

    public static final class Target {
        private final ProviderId providerId;
        private final String modelId;
        private final Optional<MultimodalContract> multimodalContract;

        public Target(ProviderId providerId, String modelId) {
            this(providerId, modelId, Optional.empty());
        }

        Target(ProviderId providerId, String modelId, Optional<MultimodalContract> multimodalContract) {
            this.providerId = Objects.requireNonNull(providerId, "providerId must not be null");
            this.multimodalContract = Objects.requireNonNull(multimodalContract, "multimodalContract must not be null");
            if (modelId == null || modelId.isBlank()) {
                throw new IllegalArgumentException("modelId must not be blank");
            }
            this.modelId = modelId;
        }

        public ProviderId providerId() { return providerId; }
        public String modelId() { return modelId; }
        public Optional<MultimodalContract> multimodalContract() { return multimodalContract; }

        @Override
        public boolean equals(Object other) {
            return other instanceof Target target && providerId == target.providerId
                    && modelId.equals(target.modelId) && multimodalContract.equals(target.multimodalContract);
        }

        @Override
        public int hashCode() {
            return Objects.hash(providerId, modelId, multimodalContract);
        }

        @Override
        public String toString() {
            return "Target[providerId=" + providerId + ", modelId=" + modelId
                    + ", multimodalContract=" + multimodalContract + "]";
        }
    }
}
