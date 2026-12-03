/*-
 * #%L
 * VSDM Client Simulator Service
 * %%
 * Copyright (C) 2025 - 2026 gematik GmbH
 * %%
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * *******
 *
 * For additional notes and disclaimer from gematik and in case of changes
 * by gematik, find details in the "Readme" file.
 * #L%
 */
package de.gematik.ti20.simsvc.client.config;

import de.gematik.ti20.simsvc.client.service.ConnectorCardService;
import de.gematik.ti20.simsvc.client.service.SmcbConnectorApi;
import de.gematik.ti20.simsvc.client.util.StorageInterceptor;
import de.gematik.zeta.sdk.BuildConfig;
import de.gematik.zeta.sdk.TpmConfig;
import de.gematik.zeta.sdk.ZetaSdk;
import de.gematik.zeta.sdk.ZetaSdkClient;
import de.gematik.zeta.sdk.attestation.model.AttestationConfig;
import de.gematik.zeta.sdk.attestation.model.PlatformProductId;
import de.gematik.zeta.sdk.authentication.AuthConfig;
import de.gematik.zeta.sdk.authentication.SubjectTokenProvider;
import de.gematik.zeta.sdk.authentication.smcb.CustomSmcbTokenProvider;
import de.gematik.zeta.sdk.network.http.client.ZetaHttpClientBuilder;
import de.gematik.zeta.sdk.storage.StorageConfig;
import io.ktor.client.plugins.logging.LogLevel;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@Slf4j
public class VsdmZetaSdkClientConfig {

  @Bean
  StorageInterceptor storageInterceptor() {
    return new StorageInterceptor();
  }

  @Bean
  public StorageConfig storageConfig(
      final StorageInterceptor storageInterceptor, final VsdmClientConfig vsdmConfig) {
    if (vsdmConfig.isInterceptStorage()) {
      return new StorageConfig.Custom(storageInterceptor);
    } else {
      return new StorageConfig.Default(
          "7aae7xXr8rnzVqjpYbosS0CFMrlprkD7jbVotm0fd+w=", null, "vsdm-client-simservice");
    }
  }

  @Bean
  public ZetaSdkClient vsdmServiceZetaSdkClient(
      final VsdmClientConfig vsdmConfig,
      final StorageConfig storageConfig,
      final ConnectorCardService connectorCardService) {
    return ZetaSdk.INSTANCE.build(
        vsdmConfig.getResourceServerUrl(),
        new BuildConfig(
            "demo-client",
            "0.2.0",
            "sdk-client",
            storageConfig,
            new TpmConfig() {},
            new AuthConfig(
                List.of("vsdservice"),
                30L,
                false,
                getTokenProvider(connectorCardService),
                AttestationConfig.software(),
                ""),
            new PlatformProductId.LinuxProductId(
                PlatformProductId.PLATFORM_LINUX, "jar", "testhub", "latest"),
            new ZetaHttpClientBuilder()
                .disableServerValidation(vsdmConfig.isDisableServerValidation())
                .logging(LogLevel.ALL),
            null,
            null));
  }

  /** ZETA-Anmeldung mit der SMC-B über den Konnektor (ExternalAuthenticate), ohne p12. */
  static SubjectTokenProvider getTokenProvider(final ConnectorCardService connectorCardService) {
    return new CustomSmcbTokenProvider(new SmcbConnectorApi(connectorCardService));
  }
}
