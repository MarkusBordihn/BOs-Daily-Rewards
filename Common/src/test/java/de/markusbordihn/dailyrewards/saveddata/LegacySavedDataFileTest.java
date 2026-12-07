/*
 * Copyright 2026 Markus Bordihn
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
 * associated documentation files (the "Software"), to deal in the Software without restriction,
 * including without limitation the rights to use, copy, modify, merge, publish, distribute,
 * sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or
 * substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
 * NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
 * DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package de.markusbordihn.dailyrewards.saveddata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LegacySavedDataFileTest {

  private static final Identifier ID = Identifier.fromNamespaceAndPath("daily_rewards", "players");
  private static final String LEGACY_FILE_ID = "daily_rewards_players";

  @TempDir Path dataFolder;

  @Test
  void copiesLegacyFileToNamespacedFolderAndKeepsIt() throws IOException {
    Files.writeString(this.dataFolder.resolve("daily_rewards_players.dat"), "legacy");

    assertTrue(LegacySavedDataFile.copyToDataFile(this.dataFolder, ID, LEGACY_FILE_ID));

    assertEquals("legacy", Files.readString(this.dataFolder.resolve("daily_rewards/players.dat")));
    assertTrue(Files.isRegularFile(this.dataFolder.resolve("daily_rewards_players.dat")));
  }

  @Test
  void keepsExistingDataFile() throws IOException {
    Files.writeString(this.dataFolder.resolve("daily_rewards_players.dat"), "legacy");
    Files.createDirectories(this.dataFolder.resolve("daily_rewards"));
    Files.writeString(this.dataFolder.resolve("daily_rewards/players.dat"), "current");

    assertFalse(LegacySavedDataFile.copyToDataFile(this.dataFolder, ID, LEGACY_FILE_ID));

    assertEquals("current", Files.readString(this.dataFolder.resolve("daily_rewards/players.dat")));
  }

  @Test
  void doesNothingWithoutLegacyFile() {
    assertFalse(LegacySavedDataFile.copyToDataFile(this.dataFolder, ID, LEGACY_FILE_ID));

    assertFalse(Files.exists(this.dataFolder.resolve("daily_rewards")));
  }
}
