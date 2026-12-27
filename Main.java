package org.example;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class Main {

    static final Set<String> KEYWORDS = new HashSet<>(Arrays.asList(
            "abstract","assert","boolean","break","byte","case","catch","char",
            "class","const","continue","default","do","double","else","enum",
            "extends","final","finally","float","for","goto","if","implements",
            "import","instanceof","int","interface","long","native","new",
            "package","private","protected","public","return","short","static",
            "strictfp","super","switch","synchronized","this","throw","throws",
            "transient","try","void","volatile","while","true","false","null","var"
    ));

    // Имена, которые нельзя переименовывать:
    static final Set<String> SAFE = new HashSet<>(Arrays.asList(
            "String","System","Object","Integer","Long","Double","Float","Boolean",
            "Character","Byte","Short","Number","Math","Thread","Runnable",
            "Exception","RuntimeException","Error","Throwable","Override",
            "Deprecated","SuppressWarnings","StringBuilder","StringBuffer",
            "InterruptedException","IOException","FileNotFoundException",
            "IllegalArgumentException","NullPointerException",
            "run","toString","equals","hashCode","clone","finalize","compareTo",
            "setPriority","getPriority","isAlive","sleep","wait","notify","notifyAll",
            "currentThread","getName","setName","start","join","interrupt",
            "out","err","println","print","printf","format",
            "length","getMessage","printStackTrace","valueOf","parseInt",
            "main","args"
    ));

    public static void main(String[] args) throws IOException {
        Scanner sc = new Scanner(System.in);
        System.out.print("Путь к папке: ");
        File folder = new File(sc.nextLine());
        if (!folder.isDirectory()) { System.out.println("Папка не найдена"); return; }

        File[] files = folder.listFiles((d, n) -> n.endsWith(".java"));
        if (files == null || files.length == 0) {
            System.out.println("Нет .java файлов"); return;
        }
        for (File f : files) obfuscate(f);
    }

    static void obfuscate(File file) throws IOException {
        List<String> tokens = tokenize(Files.readString(file.toPath()));

        Set<String> dotProtected = new HashSet<>();
        for (int i = 1; i < tokens.size(); i++) {
            String prev = tokens.get(i - 1);
            if ((prev.equals(".") || prev.equals("@") || prev.equals("::"))
                    && isIdent(tokens.get(i))) {
                dotProtected.add(tokens.get(i));
            }
        }

        String className = findClassName(tokens);

        Set<String> ids = new LinkedHashSet<>();
        boolean inImport = false;
        for (String tok : tokens) {
            if (tok.equals("import") || tok.equals("package")) { inImport = true; continue; }
            if (inImport) { if (tok.equals(";")) inImport = false; continue; }
            if (isIdent(tok)
                    && !KEYWORDS.contains(tok)
                    && !SAFE.contains(tok)
                    && !dotProtected.contains(tok)
                    && !tok.endsWith("Exception")
                    && !tok.endsWith("Error")) {
                ids.add(tok);
            }
        }
        if (className != null && !dotProtected.contains(className)) ids.add(className);

        Map<String, String> map = new LinkedHashMap<>();
        int idx = 0;
        for (String id : ids) map.put(id, makeName(idx++, ids.size()));

        StringBuilder sb = new StringBuilder();
        for (String tok : tokens) {
            String n = map.getOrDefault(tok, tok);
            if (sb.length() > 0 && needSpace(sb.charAt(sb.length() - 1), n.charAt(0))) {
                sb.append(' ');
            }
            sb.append(n);
        }

        String newName = className != null ? map.getOrDefault(className, className)
                : stripExt(file.getName());
        File out = new File(file.getParentFile(), newName + ".java");
        Files.writeString(out.toPath(), sb.toString());
        if (!out.getAbsolutePath().equals(file.getAbsolutePath())) file.delete();

        System.out.println(file.getName() + " -> " + out.getName()
                + " (переименовано: " + ids.size() + ")");
    }

    static String makeName(int i, int total) {
        String alpha = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
        if (total <= 52) return String.valueOf(alpha.charAt(i));
        return "" + alpha.charAt(i / 52) + alpha.charAt(i % 52);
    }

    static boolean needSpace(char a, char b) {
        return (Character.isLetterOrDigit(a) || a == '_')
                && (Character.isLetterOrDigit(b) || b == '_');
    }

    static boolean isIdent(String s) {
        if (s.isEmpty()) return false;
        char c0 = s.charAt(0);
        if (!Character.isLetter(c0) && c0 != '_') return false;
        for (char c : s.toCharArray())
            if (!Character.isLetterOrDigit(c) && c != '_') return false;
        return true;
    }

    static String findClassName(List<String> tokens) {
        for (int i = 0; i < tokens.size() - 1; i++) {
            if ((tokens.get(i).equals("class")
                    || tokens.get(i).equals("interface")
                    || tokens.get(i).equals("enum"))
                    && isIdent(tokens.get(i + 1)))
                return tokens.get(i + 1);
        }
        return null;
    }

    static String stripExt(String name) {
        return name.endsWith(".java") ? name.substring(0, name.length() - 5) : name;
    }

    static List<String> tokenize(String code) {
        List<String> tokens = new ArrayList<>();
        int i = 0, n = code.length();
        while (i < n) {
            char c = code.charAt(i);

            if (Character.isWhitespace(c)) { i++; continue; }

            if (c == '/' && i + 1 < n && code.charAt(i + 1) == '/') {
                while (i < n && code.charAt(i) != '\n') i++;
                continue;
            }
            if (c == '/' && i + 1 < n && code.charAt(i + 1) == '*') {
                i += 2;
                while (i + 1 < n && !(code.charAt(i) == '*' && code.charAt(i + 1) == '/')) i++;
                i += 2;
                continue;
            }
            if (c == '"') {
                int s = i++;
                while (i < n && code.charAt(i) != '"') {
                    if (code.charAt(i) == '\\') i++;
                    i++;
                }
                i++;
                tokens.add(code.substring(s, Math.min(i, n)));
                continue;
            }
            if (c == '\'') {
                int s = i++;
                while (i < n && code.charAt(i) != '\'') {
                    if (code.charAt(i) == '\\') i++;
                    i++;
                }
                i++;
                tokens.add(code.substring(s, Math.min(i, n)));
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int s = i++;
                while (i < n && (Character.isLetterOrDigit(code.charAt(i))
                        || code.charAt(i) == '_')) i++;
                tokens.add(code.substring(s, i));
                continue;
            }
            if (Character.isDigit(c)) {
                int s = i++;
                while (i < n && (Character.isLetterOrDigit(code.charAt(i))
                        || code.charAt(i) == '.' || code.charAt(i) == '_')) i++;
                tokens.add(code.substring(s, i));
                continue;
            }
            tokens.add(String.valueOf(c));
            i++;
        }
        return tokens;
    }
}
