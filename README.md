<img align="right" width="250" height="47" src="images/Gematik_Logo_Flag_With_Background.png"/><br/>

# TI 2.0 Testhub
> [!CAUTION]
> This project is intended for testing and development purposes only.

An environment to develop and test applications for the German Telematics
Infrastructure 2.0 (TI 2.0).

- Run core TI 2.0 services protected by ZETA Guard locally
- Utilize E2E tests written to validate your custom service(VSDM, PoPP)
- Verify your custom ZETA Client can work with the official ZETA Guard
- Connect your application to a mock TI 2.0
- Use LIANA as a simulated Konnektor with virtual card terminals, eGK and SMC-B

# Getting Started

## Acquire SMC-B Certificate

ZETA requires an SMC-B certificate to work. Follow these steps:

1. Request a test SMC-B certificate
   from [gematik Anfrageportal](https://service.gematik.de/servicedesk/customer/portal/37/create/198)
   You will receive the certificate from Gematik as a ZIP file.
2. In the ZIP file locate a `.p12` file whose filename includes `AUT_E256_`.
3. Extract the file and rename it to `smcb_private.p12`
4. Place the file in the `infra/docker/backend/zeta/smcb-private` folder

## Install Required Software

- Java 21
- Docker
- Docker Compose
- Optional: A GUI for Docker (e.g. Docker Desktop) can be helpful for monitoring containers and viewing logs.
  We had good results with [Rancher Desktop](https://rancherdesktop.io/), which is a free and open source alternative to
  Docker Desktop.


## Verify System

To verify the above configurations you should first run the Testhub Doctor before starting docker containers and tests.
For more information please refer to: [Testhub Doctor](TESTHUB_DOCTOR.md) 

## Start Docker Containers

1. Build required Docker images locally:
   ```bash
    ./mvnw clean install -Pdocker -DskipTests
    ```
2. Remove Docker containers from previous runs:
    ```bash
    docker compose -f ./infra/docker/compose-local.yaml --profile full down -v
    ```
3. Start Docker containers:
    ```bash
    docker compose -f ./infra/docker/compose-local.yaml --profile full up -d --wait --remove-orphans
    ```

### Port Configuration

Host ports are defined in [`infra/docker/.env`](./infra/docker/.env).
Docker Compose loads this file automatically. You can customize these to fit your environment. For more information
refer to the
[user manual configuration section](https://gematik.github.io/ti2.0-testhub/#_port_configuration_via_env_file).

```bash
# Example: remap VSDM server from 9130 to 19130
PORT_VSDM_SERVER=19130 docker compose -f ./infra/docker/compose-local.yaml --profile full up -d --wait
```

A full list of available port variables and their defaults is documented in the
[user manual configuration section](https://gematik.github.io/ti2.0-testhub/#_port_configuration_via_env_file).

To learn about additional scenarios and available `docker compose` profiles refer to
the [Docker Compose Profiles section in the user manual](https://gematik.github.io/ti2.0-testhub/#_docker_compose_profiles).

# Usage

## Running Tests

To verify Testhub is working as expected run the VSDM2 integration tests:

```bash
./mvnw -pl test/vsdm-testsuite/ -Dit.test="Vsdm*IT" -Dskip.inttests=false verify
```

Additional E2E tests can be found in `test/`.

## Running Tests Manually

Tests are written using Cucumber and Gherkin. The files are located in `test/`.

To execute tests manually using IntelliJ:

1. Install the plugins Gherkin and Cucumber for Java.
2. [Configure IntelliJ using the Tiger manual](https://gematik.github.io/app-Tiger/Tiger-User-Manual.html#intellij)
3. Locate your desired test case and run it in IntelliJ

## LIANA (Konnektor Simulator)

Konnektor and cards come from [LIANA](https://hub.docker.com/r/gematik1/liana), gematik's Konnektor simulator. It
runs as service `liana` in the profiles `full` and `ps-only` and offers the Konnektor services (`connector.sds`, SOAP)
with virtual card terminals holding eGK and SMC-B. LIANA creates the SMC-B from your `smcb_private.p12`, so no card
reader or hardware Konnektor is needed. Cards are inserted and removed in the Control Center at http://localhost:9090/
or through its Admin API; LIANA's traffic appears in the Tiger log.

To connect your own Primärsystem to LIANA, see
[Use LIANA as Konnektor](https://gematik.github.io/ti2.0-testhub/#lianaKonnektor) in the user manual. Ports, volumes
and configuration of the service: [infra/docker/liana/README.md](./infra/docker/liana/README.md).

# Release Notes

See [ReleaseNotes.md](./ReleaseNotes.md) for all information regarding the (latest) releases.

# User Manual

The [Testhub user manual](https://gematik.github.io/ti2.0-testhub/) is available
online. Make sure to check [the Troubleshooting
section](https://gematik.github.io/ti2.0-testhub/#_faq_troubleshooting) if you run
into any issues.

# Getting Help

When requesting help or reporting issues please include the following information:

- What operating system are you running? Which CPU architecture? How many CPUs
  are available? How much memory does your machine have?
- Which commands are you running so that we can reproduce the issue. What is the
  outcome?
- Supply any applicable logs. You can use [docker
  logs](https://docs.docker.com/reference/cli/docker/container/logs/).

You can request help or report an issue through [gematik
Anfrageportal](https://service.gematik.de/servicedesk/customer/portal/37).

# Contributing

If you want to contribute, please check our [CONTRIBUTING.md](./CONTRIBUTING.md).

## License

Copyright 2026 gematik GmbH

Apache License, Version 2.0

See the [LICENSE](./LICENSE) for the specific language governing permissions and limitations under the License.

## Additional Notes and Disclaimer from gematik GmbH

1. Copyright notice: Each published work result is accompanied by an explicit statement of the license conditions for
   use. These are regularly typical conditions in connection with open source or free software. Programs
   described/provided/linked here are free software, unless otherwise stated.
2. Permission notice: Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
   associated documentation files (the "Software"), to deal in the Software without restriction, including without
   limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the
   Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:
    1. The copyright notice (Item 1) and the permission notice (Item 2) shall be included in all copies or substantial
       portions of the Software.
    2. The software is provided "as is" without warranty of any kind, either express or implied, including, but not
       limited to, the warranties of fitness for a particular purpose, merchantability, and/or non-infringement. The
       authors or copyright holders shall not be liable in any manner whatsoever for any damages or other claims arising
       from, out of or in connection with the software or the use or other dealings with the software, whether in an
       action of contract, tort, or otherwise.
    3. The software is the result of research and development activities, therefore not necessarily quality assured and
       without the character of a liable product. For this reason, gematik does not provide any support or other user
       assistance (unless otherwise stated in individual cases and without justification of a legal obligation).
       Furthermore, there is no claim to further development and adaptation of the results to a more current state of
       the art.
3. Gematik may remove published results temporarily or permanently from the place of publication at any time without
   prior notice or justification.
4. Please note: Parts of this code may have been generated using AI-supported technology. Please take this into account,
   especially when troubleshooting, for security analyses and possible adjustments.
