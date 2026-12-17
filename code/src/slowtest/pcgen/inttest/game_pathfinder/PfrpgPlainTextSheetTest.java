package pcgen.inttest.game_pathfinder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import pcgen.LocaleDependentTestCase;
import pcgen.system.Main;
import pcgen.util.GracefulExit;
import pcgen.util.TestHelper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The plain text sheet pads its columns with FOR.1,((W-STRLEN[x])).INTVAL loops. The .INTVAL
 * suffix used to make every loop bound 0 (no padding at all), and pads between two tokens got a
 * separator space on each side. Every stat and short skill line must line up under its header.
 */
class PfrpgPlainTextSheetTest
{
	private static final String TEST_CONFIG_FILE = "config.ini.junit";

	@TempDir
	Path tempDir;

	@BeforeEach
	void setUp()
	{
		LocaleDependentTestCase.before(Locale.US);
	}

	@AfterEach
	void tearDown()
	{
		LocaleDependentTestCase.after();
		GracefulExit.registerExitFunction(System::exit);
	}

	@Test
	void columnsLineUp() throws IOException
	{
		Path settingsDir = Files.createDirectories(tempDir.resolve("testsuite"));
		TestHelper.createDummySettingsFile(tempDir.resolve(TEST_CONFIG_FILE).toString(), settingsDir.toString(),
			TestHelper.findDataFolder());
		Path out = tempDir.resolve("sheet.txt");
		GracefulExit.registerExitFunction(status -> assertEquals(0, status, "export failed"));
		Main.main("--character", "code/testsuite/PCGfiles/pf_Paladin.pcg", "--exportsheet",
			"outputsheets/d20/fantasy/text/csheet_plain.TXT", "--outputfile", out.toString(),
			"--settingsdir", tempDir.toString(), "--configfilename", TEST_CONFIG_FILE);

		List<String> lines = Files.readAllLines(out);
		int stats = lines.indexOf("Stat    Score   Mod");
		assertTrue(stats >= 0, "stat header");
		for (String line : lines.subList(stats + 1, stats + 7))
		{
			// "STR     18      (+4)": name in 8 columns, score in 8, then the modifier
			assertTrue(line.matches("[A-Z]{3} {5}\\d+ +\\([+-]\\d+\\)") && line.indexOf('(') == 16, "stat line: " + line);
		}
		int skills = lines.indexOf("Skill                   Total   Rnk     Stat    Msc");
		assertTrue(skills >= 0, "skill header");
		int checked = 0;
		for (String line : lines.subList(skills + 1, lines.size()))
		{
			if (line.startsWith("---") || line.isBlank())
			{
				break;
			}
			String name = line.substring(0, Math.min(24, line.length())).strip();
			if (name.length() < 22)
			{
				// columns start at 24, 32, 40 and 48
				assertTrue(line.length() > 48 && line.charAt(23) == ' ' && line.charAt(24) != ' '
					&& line.charAt(31) == ' ' && line.charAt(32) != ' ' && line.charAt(39) == ' '
					&& line.charAt(40) != ' ' && line.charAt(47) == ' ' && line.charAt(48) != ' ', "skill line: " + line);
				checked++;
			}
		}
		assertTrue(checked > 10, "skill lines checked: " + checked);
		// the special abilities section was an XML fragment copied from base.xml
		assertTrue(lines.stream().noneMatch(line -> line.contains("</") || line.contains("SPELLBOOKNAME")),
			"markup or unparsed token in plain text");
	}

	/**
	 * A character whose sources cannot be read made the batch export throw a
	 * NullPointerException instead of failing with a message.
	 */
	@Test
	void unreadableSourcesFailCleanly() throws IOException
	{
		Path settingsDir = Files.createDirectories(tempDir.resolve("testsuite"));
		TestHelper.createDummySettingsFile(tempDir.resolve(TEST_CONFIG_FILE).toString(), settingsDir.toString(),
			TestHelper.findDataFolder());
		int[] status = {-1};
		GracefulExit.registerExitFunction(code -> status[0] = code);
		Main.main("--character", "code/testsuite/PCGfiles/none_derth.pcg", "--exportsheet",
			"outputsheets/d20/fantasy/text/csheet_plain.TXT", "--outputfile", tempDir.resolve("x.txt").toString(),
			"--settingsdir", tempDir.toString(), "--configfilename", TEST_CONFIG_FILE);
		assertEquals(1, status[0], "exit status");
	}
}
