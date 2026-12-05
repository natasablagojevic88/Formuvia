package rs.formuvia.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * A class that implements ExecuteQuery runs inside one transaction: DatabaseServiceImpl.readQuery commits it at the
 * end or rolls all of it back. A call on the DatabaseService without the connection takes another connection from the
 * pool and commits on its own, so a later error no longer undoes it (JobDelete once deleted the job that way). Every
 * call in such a class has to pass the connection it was given.
 *
 * The test reads the sources, so a new class or a new call is checked without being listed here.
 */
class ExecuteQueryConnectionTest {

	private static final Path SOURCES = Path.of("src/main/java");

	private static final Pattern IMPLEMENTS_EXECUTE_QUERY = Pattern.compile("implements\\s+[^{]*\\bExecuteQuery\\b");
	private static final Pattern CALL = Pattern.compile(
			"\\b(?:this\\.)?databaseService\\s*\\.\\s*(findAll|findById|createTable|save|delete|exists|executeNativeQuery|executeUpdateQuery|executeQuery|generateUUID|getUser)\\s*\\(");
	private static final Pattern METHOD = Pattern.compile(
			"\\n\\t(?:(?:public|private|protected|static|final|synchronized)\\s+)*[\\w<>\\[\\], ?]+\\s+(\\w+)\\s*\\([^)]*\\)\\s*(?:throws [\\w, .]+)?\\s*\\{");

	/**
	 * Static helpers that are also called from outside a transaction and choose by "connection == null". The branch
	 * without the connection is there for those callers.
	 */
	private static final Map<String, String> WITHOUT_CONNECTION_ON_PURPOSE = Map.of(
			"ExecuteProcess.processRunning", "BpmModelServiceImpl.getDelete asks before it deletes, with no transaction",
			"UpdateColumnModel.findColumnList", "called with null after the transaction was committed",
			"UpdateColumnModel.loadModelStaticList", "fills the codebook in its own thread, after the commit");

	private static String withoutComments(String source) {
		String noBlock = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL).matcher(source)
				.replaceAll(m -> m.group().replaceAll("[^\\n]", " "));
		return noBlock.replaceAll("//[^\\n]*", "");
	}

	/** The arguments of the call whose "(" is at open, split at the commas of the top level. */
	private static List<String> arguments(String source, int open) {
		List<String> result = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		int depth = 0;
		char quote = 0;
		for (int i = open; i < source.length(); i++) {
			char c = source.charAt(i);
			if (quote != 0) {
				current.append(c);
				if (c == '\\')
					current.append(source.charAt(++i));
				else if (c == quote)
					quote = 0;
				continue;
			}
			if (c == '"' || c == '\'') {
				quote = c;
				current.append(c);
			} else if (c == '(') {
				if (depth++ > 0)
					current.append(c);
			} else if (c == ')') {
				if (--depth == 0) {
					result.add(current.toString().trim());
					return result;
				}
				current.append(c);
			} else if (c == ',' && depth == 1) {
				result.add(current.toString().trim());
				current.setLength(0);
			} else {
				current.append(c);
			}
		}
		throw new IllegalStateException("unclosed call");
	}

	private static String enclosingMethod(String source, int position) {
		String name = "?";
		Matcher matcher = METHOD.matcher(source.substring(0, position));
		while (matcher.find())
			name = matcher.group(1);
		return name;
	}

	private static List<String> callsWithoutConnection() throws IOException {
		List<String> found = new ArrayList<>();
		try (Stream<Path> files = Files.walk(SOURCES)) {
			for (Path file : files.filter(a -> a.toString().endsWith(".java")).toList()) {
				String source = withoutComments(Files.readString(file));
				if (!IMPLEMENTS_EXECUTE_QUERY.matcher(source).find())
					continue;
				String className = file.getFileName().toString().replace(".java", "");
				Matcher call = CALL.matcher(source);
				while (call.find()) {
					List<String> arguments = arguments(source, call.end() - 1);
					String last = arguments.getLast();
					if (last.matches("\\w*[cC]onnection\\w*"))
						continue;
					String method = className + "." + enclosingMethod(source, call.start());
					if (WITHOUT_CONNECTION_ON_PURPOSE.containsKey(method))
						continue;
					int line = source.substring(0, call.start()).split("\n", -1).length;
					found.add(file.toString().replace('\\', '/') + ":" + line + " " + method + " -> " + call.group(1)
							+ "(" + String.join(", ", arguments) + ")");
				}
			}
		}
		return found;
	}

	@Test
	void everyCallInsideATransactionPassesTheConnection() throws IOException {
		assertEquals(List.of(), callsWithoutConnection(),
				"these calls commit on their own, outside the transaction of their ExecuteQuery");
	}

	@Test
	void theCheckSeesTheClassesItShouldSee() throws IOException {
		// if the pattern stopped matching, the test above would pass with nothing checked
		long classes;
		try (Stream<Path> files = Files.walk(SOURCES)) {
			classes = files.filter(a -> a.toString().endsWith(".java")).filter(a -> {
				try {
					return IMPLEMENTS_EXECUTE_QUERY.matcher(withoutComments(Files.readString(a))).find();
				} catch (IOException e) {
					throw new IllegalStateException(e);
				}
			}).count();
		}
		assertTrue(classes > 40, "only " + classes + " classes implementing ExecuteQuery were found");
	}
}
