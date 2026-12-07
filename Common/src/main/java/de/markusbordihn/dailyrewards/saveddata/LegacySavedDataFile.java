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

import de.markusbordihn.dailyrewards.Constants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class LegacySavedDataFile {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private LegacySavedDataFile() {}

  public static <T extends SavedData> T computeIfAbsent(
      SavedDataStorage storage, Path dataFolder, SavedDataType<T> type, String legacyFileId) {
    copyToDataFile(dataFolder, type.id(), legacyFileId);
    return storage.computeIfAbsent(type);
  }

  public static boolean copyToDataFile(Path dataFolder, Identifier id, String legacyFileId) {
    Path legacyFile = dataFolder.resolve(legacyFileId + ".dat");
    Path dataFile = id.withSuffix(".dat").resolveAgainst(dataFolder);
    if (!Files.isRegularFile(legacyFile) || Files.exists(dataFile)) {
      return false;
    }

    try {
      Files.createDirectories(dataFile.getParent());
      Files.copy(legacyFile, dataFile);
      log.info("Copied {} to {}, the old file is kept as backup.", legacyFile, dataFile);
      return true;
    } catch (IOException exception) {
      log.error("Unable to copy {} to {}: {}", legacyFile, dataFile, exception.getMessage());
      return false;
    }
  }
}
