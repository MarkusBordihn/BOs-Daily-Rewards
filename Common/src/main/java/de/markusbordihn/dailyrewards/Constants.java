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

package de.markusbordihn.dailyrewards;

import java.nio.file.Path;
import java.nio.file.Paths;

public final class Constants {

  public static final String LOG_NAME = "Daily Rewards";
  public static final String LOG_ICON = "💰";
  public static final String LOG_ICON_NAME = LOG_ICON + " " + LOG_NAME;
  public static final String LOG_REGISTER_PREFIX = LOG_ICON + " Register " + LOG_NAME;
  public static final String LOG_SUB_REGISTER_PREFIX = "- Register " + LOG_NAME;
  public static final String MOD_ID = "daily_rewards";
  public static final String MOD_NAME = "Daily Rewards";
  public static final String MOD_URL = "https://www.curseforge.com/minecraft/mc-mods/daily-rewards";

  // Lower case as recommended for commands.
  public static final String MOD_COMMAND = "dailyrewards";

  public static final String TEXT_PREFIX = "text.daily_rewards.";

  public static final int FONT_COLOR_BLACK = 0xFF000000;
  public static final int FONT_COLOR_DARK_GRAY = 0xFF404040;
  public static final int FONT_COLOR_GRAY = 0xFF707070;
  public static final int FONT_COLOR_GREEN = 0xFF55FF55;
  public static final int FONT_COLOR_DARK_GREEN = 0xFF00AA00;
  public static final int FONT_COLOR_RED = 0xFFFF5555;
  public static final int FONT_COLOR_YELLOW = 0xFFFFFF55;
  public static final int FONT_COLOR_GOLD = 0xFFFFAA00;
  public static final int FONT_COLOR_WHITE = 0xFFFFFFFF;

  public static Path GAME_DIR = Paths.get("").toAbsolutePath();
  public static Path CONFIG_DIR = GAME_DIR.resolve("config");

  public static boolean IS_FABRIC = false;
  public static boolean IS_FORGE = false;
  public static boolean IS_NEOFORGE = false;

  private Constants() {}
}
