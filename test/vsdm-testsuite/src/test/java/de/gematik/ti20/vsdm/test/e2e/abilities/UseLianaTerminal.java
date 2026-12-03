/*-
 * #%L
 * VSDM 2.0 Testsuite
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
package de.gematik.ti20.vsdm.test.e2e.abilities;

import de.gematik.ti20.vsdm.test.util.LianaTerminal;
import net.serenitybdd.screenplay.Ability;
import net.serenitybdd.screenplay.Actor;

/** Kartenterminal des Primärsystems in LIANA (Konnektor-Simulator). */
public class UseLianaTerminal implements Ability {

  private final LianaTerminal terminal;

  private UseLianaTerminal(final LianaTerminal terminal) {
    this.terminal = terminal;
  }

  public static UseLianaTerminal with(final LianaTerminal terminal) {
    return new UseLianaTerminal(terminal);
  }

  public static LianaTerminal as(final Actor actor) {
    return actor.abilityTo(UseLianaTerminal.class).terminal;
  }

  @Override
  public String toString() {
    return "use LIANA card terminal " + terminal.terminalId();
  }
}
