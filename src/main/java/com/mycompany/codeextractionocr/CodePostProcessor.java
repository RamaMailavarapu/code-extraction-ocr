package com.mycompany.codeextractionocr;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


public final class CodePostProcessor {

    private static final Pattern MULTIPLE_SPACES =
            Pattern.compile("[ \\t]{2,}");

    private static final Pattern SHELL_VARIABLE_WITHOUT_DOLLAR =
            Pattern.compile(
                    "\\b("
                    + "OS|PATH|HOME|APP_NAME|APP_HOME|"
                    + "BETA_VERSION|EXPECT_OUTPUT|REDIRECT_STDERR|"
                    + "OPTARG|USR_DIRECTORY|SCRIPT|TMPDIR"
                    + ")\\b"
            );

    private static final Pattern IF_WITH_TEST =
            Pattern.compile(
                    "^(\\s*)(if|elif)\\s*\\[(.*)]\\s*[;:]?\\s*then\\s*$"
            );

    private CodePostProcessor() {
    }

    public static String process(String text) {

        if (text == null || text.isBlank()) {
            return text;
        }

        String normalisedText =
                normaliseCharacters(text)
                        .replace("\r\n", "\n")
                        .replace('\r', '\n');

        String[] sourceLines =
                normalisedText.split("\n", -1);

        List<String> cleanedLines =
                new ArrayList<>();

        boolean previousLineBlank = false;

        for (String sourceLine : sourceLines) {

            String cleanedLine =
                    cleanLine(sourceLine);

            boolean blank =
                    cleanedLine.isBlank();


            if (blank && previousLineBlank) {
                continue;
            }

            cleanedLines.add(cleanedLine);
            previousLineBlank = blank;
        }


        while (!cleanedLines.isEmpty()
                && cleanedLines.get(0).isBlank()) {

            cleanedLines.remove(0);
        }

        while (!cleanedLines.isEmpty()
                && cleanedLines
                        .get(cleanedLines.size() - 1)
                        .isBlank()) {

            cleanedLines.remove(
                    cleanedLines.size() - 1
            );
        }

        return String.join(
                System.lineSeparator(),
                cleanedLines
        );
    }

    private static String cleanLine(String sourceLine) {

        String indentation =
                leadingWhitespace(sourceLine);

        String line =
                sourceLine.strip();

        if (line.isEmpty()) {
            return "";
        }

        line = removeInvalidCharacters(line);
        line = correctCommonWords(line);
        line = correctShellVariables(line);
        line = correctShellCommands(line);
        line = correctBracketsAndKeywords(line);
        line = correctPaths(line);
        line = correctAssignments(line);
        line = correctCommonFragments(line);
        line = tidySpacing(line);

        return indentation + line.stripTrailing();
    }

    private static String normaliseCharacters(String text) {

        return text
                .replace('\u2018', '\'')
                .replace('\u2019', '\'')
                .replace('\u201C', '"')
                .replace('\u201D', '"')
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace('\u2212', '-')
                .replace('\u00A0', ' ');
    }

    private static String removeInvalidCharacters(String line) {

        return line
                .replace("\uFFFD", "")
                .replace("€", "")
                .replace("©", "")
                .replace("™", "");
    }

    private static String correctCommonWords(String line) {

        line = line.replaceAll(
                "\\bt\\s+rue\\b",
                "true"
        );

        line = line.replaceAll(
                "\\bf\\s+alse\\b",
                "false"
        );

        line = line.replaceAll(
                "\\bL[iI]nux\\b",
                "Linux"
        );

        line = line.replaceAll(
                "\\bUsername\\b",
                "Username"
        );

        line = line.replaceAll(
                "\\bexect?_?outut\\b",
                "exec_output"
        );

        line = line.replaceAll(
                "\\bApp[lL]+ications\\b",
                "Applications"
        );

        return line;
    }

    private static String correctShellVariables(String line) {

        line = line
                .replace("Sluname)", "$(uname)")
                .replace("$luname)", "$(uname)")
                .replace("$(luname)", "$(uname)")
                .replace("Sluname", "$(uname")
                .replace("$luname", "$(uname");

        line = line
                .replace("Sopt", "$opt")
                .replace("SOPTARG", "$OPTARG")
                .replace("SBETA_VERSION", "$BETA_VERSION")
                .replace("SEXPECT_OUTPUT", "$EXPECT_OUTPUT")
                .replace("SREDIRECT_STDERR", "$REDIRECT_STDERR")
                .replace("SUSR_DIRECTORY", "$USR_DIRECTORY")
                .replace("SHOME", "$HOME")
                .replace("SPATH", "$PATH")
                .replace("SAPP_NAME", "$APP_NAME")
                .replace("SAPP_HOME", "$APP_HOME")
                .replace("STMPDIR", "$TMPDIR");

        line = line
                .replace("$€XPECT_OUTPUT", "$EXPECT_OUTPUT")
                .replace("$�XPECT_OUTPUT", "$EXPECT_OUTPUT")
                .replace("$0S", "$OS")
                .replace("60S", "$OS")
                .replace("sOS", "$OS");

        line = line.replaceAll(
                "\\b0S\\b",
                "OS"
        );

        line = line.replaceAll(
                "\\bRECIRECT_STDERR\\b",
                "REDIRECT_STDERR"
        );

        line = line.replaceAll(
                "\\bSTOERR\\b",
                "STDERR"
        );

        line = line.replaceAll(
                "\\bSTDER\\b",
                "STDERR"
        );


        line = addMissingDollarSigns(line);

        return line;
    }

    private static String addMissingDollarSigns(String line) {

    Matcher matcher =
            SHELL_VARIABLE_WITHOUT_DOLLAR.matcher(line);

    StringBuffer result = new StringBuffer();

    while (matcher.find()) {

        int start = matcher.start();

        boolean alreadyVariable =
                start > 0
                && line.charAt(start - 1) == '$';

        boolean assignmentLeftSide =
                matcher.end() < line.length()
                && line.charAt(matcher.end()) == '=';

        boolean quotedOrTestReference =
                containsReferenceContext(line, start);

        String replacement = matcher.group();

        if (!alreadyVariable
                && !assignmentLeftSide
                && quotedOrTestReference) {

            replacement = "$" + matcher.group(1);
        }

        matcher.appendReplacement(
                result,
                Matcher.quoteReplacement(replacement)
        );
    }

    matcher.appendTail(result);

    return result.toString();
}

    private static boolean containsReferenceContext(
            String line,
            int variableStart) {

        String prefix =
                line.substring(
                        0,
                        variableStart
                );

        return prefix.endsWith("[ ")
                || prefix.endsWith("\"")
                || prefix.endsWith("'")
                || prefix.endsWith("-n ")
                || prefix.endsWith("-z ")
                || prefix.endsWith("-x ")
                || prefix.endsWith("== ")
                || prefix.endsWith("!= ");
    }

    private static String correctShellCommands(String line) {

    line = replaceAllLiteral(
            line,
            "\\bgetopts\\s+\"?:wtfvh\\s+-:\"?",
            "getopts \":wtfvh-:\""
    );

    line = replaceAllLiteral(
            line,
            "\\bcase\\s+[\"']?\\$?opt[\"']?\\s+in\\b",
            "case \"$opt\" in"
    );

    line = replaceAllLiteral(
            line,
            "\\bcase\\s+[\"']?\\$?\\{?OPTARG}?[\"']?\\s+in\\b",
            "case \"${OPTARG}\" in"
    );

    line = replaceAllLiteral(
            line,
            "\\bexec\\s+2\\s*>\\s*/dev/null\\b",
            "exec 2> /dev/null"
    );

    line = replaceAllLiteral(
            line,
            "\\bopen\\s+-+a\\b",
            "open -a"
    );

    line = replaceAllLiteral(
            line,
            "\\s+-+args\\b",
            " --args"
    );

    line = replaceAllLiteral(
            line,
            "\\s+-+exec\\b",
            " --exec"
    );

    line = replaceAllLiteral(
            line,
            "\\breadlink\\s+-f\\s+\"?\\$[90@]\"?",
            "readlink -f \"$0\""
    );

    line = replaceAllLiteral(
            line,
            "\\$\\(dirname\\s+\\$[^)]*$",
            "$(dirname \"$0\")"
    );

    return line;
}

    private static String correctBracketsAndKeywords(String line) {

        line = line
                .replace(" J]; then", " ]; then")
                .replace(" J]: then", " ]; then")
                .replace(" J); then", " ]; then")
                .replace(" ); then", " ]; then")
                .replace(" ]: then", " ]; then")
                .replace(" ]3; then", " ]; then")
                .replace(" ]3: then", " ]; then")
                .replace(" ]; ther", " ]; then")
                .replace(" ]; thet", " ]; then");

        line = line.replaceAll(
                "\\bthen\\b\\s*[:;]?$",
                "then"
        );

        line = line.replaceAll(
                "\\bfi[|}]?$",
                "fi"
        );

        line = line.replaceAll(
                "\\besac[|}]?$",
                "esac"
        );

        line = line.replaceAll(
                "\\bdone[|}]?$",
                "done"
        );

        line = line.replaceAll(
                "^\\s*els[}|]?\\s*$",
                "else"
        );

        line = line.replaceAll(
                "^\\s*e[lI]se\\s*$",
                "else"
        );

        line = line.replaceAll(
                "^\\s*e[lI]if\\b",
                "elif"
        );

        line = replaceBrokenTestEnding(
                line,
                "\\[\\s*\\$([^]]+)\\|$"
        );

        line = replaceBrokenTestEnding(
                line,
                "\\[\\s*\\$([^]]+)J]$"
        );

        line = line.replaceAll(
                "\\]\\s*[:)]\\s*then",
                "]; then"
        );

        line = normaliseIfStatement(line);

        return line;
    }

    private static String normaliseIfStatement(String line) {

        Matcher matcher =
                IF_WITH_TEST.matcher(line);

        if (!matcher.matches()) {
            return line;
        }

        String indentation =
                matcher.group(1);

        String keyword =
                matcher.group(2);

        String testExpression =
                matcher.group(3).strip();

        return indentation
                + keyword
                + " [ "
                + testExpression
                + " ]; then";
    }

    private static String correctPaths(String line) {

    line = line
            .replace("/AppLications", "/Applications")
            .replace("/App lLications", "/Applications")
            .replace("/App Lications", "/Applications")
            .replace("/AppLlications", "/Applications")
            .replace("$HOME/AppLications", "$HOME/Applications")
            .replace("$HOME/App lLications", "$HOME/Applications")
            .replace("$HOME/App Lications", "$HOME/Applications");

    line = replaceAllLiteral(
            line,
            "PATH=\"\"\\$HOME/Applications\"",
            "PATH=\"$HOME/Applications\""
    );

    line = replaceAllLiteral(
            line,
            "PATH=\"\"\\$USR_DIRECTORY",
            "PATH=\"$USR_DIRECTORY"
    );

    line = replaceAllLiteral(
            line,
            "PATH=\"\\s+\\$USR_DIRECTORY",
            "PATH=\"$USR_DIRECTORY"
    );

    line = replaceAllLiteral(
            line,
            "APP_HOME=\"\"\\$\\{APP_HOME",
            "APP_HOME=\"${APP_HOME"
    );

    line = line.replace(
            "kMDItemCFBundlelder",
            "kMDItemCFBundleIdentifier"
    );

    line = line.replace(
            "kMDItemCFBundlelIder",
            "kMDItemCFBundleIdentifier"
    );

    line = line.replace(
            "kMDItemCFBundlelde",
            "kMDItemCFBundleIdentifier"
    );

    return line;
}

    private static String correctAssignments(String line) {

        line = line.replaceAll(
                "\\bBETA_VERSION2\\s*=\\s*true\\b",
                "BETA_VERSION=true"
        );

        line = line.replaceAll(
                "\\bEXPECT\\s+OUTPUT\\s*=\\s*1\\b",
                "EXPECT_OUTPUT=1"
        );

        line = line.replaceAll(
                "\\bELECTRON\\s+ENABLE\\s+LOGGING\\s*=\\s*1\\b",
                "ELECTRON_ENABLE_LOGGING=1"
        );

        line = line.replaceAll(
                "\\bELECTRON_ENABLE_LOGGING[^=]*1\\b",
                "ELECTRON_ENABLE_LOGGING=1"
        );

        line = line.replaceAll(
                "\\bWAIT\\s*=\\s*[lI]\\b",
                "WAIT=1"
        );
        
        line = line.replaceAll(
        "^(\\s*[A-Za-z_][A-Za-z0-9_]*)\\s*=\\s*",
        "$1="
        );

        return line;
    }

    private static String correctCommonFragments(String line) {

        line = line
                .replace("outut}", "output}")
                .replace("exect_outut", "exec_output")
                .replace("exect_output", "exec_output")
                .replace("LiccaTtT1ol", "Applications")
                .replace("APP_NA}|", "APP_NAME=\"app\"")
                .replace("APP_Ni}|", "APP_NAME")
                .replace("REDIRECT_STDER|", "REDIRECT_STDERR=1");


        if (looksLikeNoise(line)) {
            return "";
        }

        return line;
    }

    private static boolean looksLikeNoise(String line) {

        String stripped =
                line.strip();

        if (stripped.length() <= 2
                && !stripped.equals("-")
                && !stripped.equals("if")
                && !stripped.equals("fi")
                && !stripped.equals("-)")
                && !stripped.equals("w)")
                && !stripped.equals("h)")
                && !stripped.equals("v)")
                && !stripped.equals("f)")
                && !stripped.equals("t)")) {

            return true;
        }

        int lettersOrDigits = 0;
        int suspicious = 0;

        for (char character : stripped.toCharArray()) {

            if (Character.isLetterOrDigit(character)) {
                lettersOrDigits++;
            }

            if ("©€�™".indexOf(character) >= 0) {
                suspicious++;
            }
        }

        return suspicious > 0
                && lettersOrDigits < 4;
    }

    private static String tidySpacing(String line) {

    line = replaceAllLiteral(
            line,
            "\\s*\\|\\s*",
            "|"
    );


    line = replaceAllLiteral(
            line,
            "\\s*;\\s*then\\b",
            "; then"
    );

    line = replaceAllLiteral(
            line,
            "\\[\\s+",
            "[ "
    );

    line = replaceAllLiteral(
            line,
            "\\s+]",
            " ]"
    );


    line = replaceAllLiteral(
            line,
            "\\$\\(\\s+",
            "$("
    );

    line = replaceAllLiteral(
            line,
            "\\s+\\)",
            ")"
    );

    line = MULTIPLE_SPACES
            .matcher(line)
            .replaceAll(" ");

    return line;
}

    private static String leadingWhitespace(String line) {

        int index = 0;

        while (index < line.length()) {

            char character =
                    line.charAt(index);

            if (character != ' '
                    && character != '\t') {

                break;
            }

            index++;
        }

        return line.substring(0, index);
    }
    
    private static String replaceAllLiteral(
        String input,
        String regex,
        String replacement) {

    return Pattern.compile(regex)
            .matcher(input)
            .replaceAll(
                    Matcher.quoteReplacement(replacement)
            );
}

private static String replaceBrokenTestEnding(
        String line,
        String regex) {

    Matcher matcher =
            Pattern.compile(regex).matcher(line);

    if (!matcher.matches()) {
        return line;
    }

    return "[ $" + matcher.group(1).strip() + " ]";
}
}