import java.io.*;
import java.util.*;

public class Lexer {

    public enum TokenType {
        LINE_NUMBER, IDENTIFIER, NUMBER, KEYWORD, STRING,
        OPERATOR, DELIMITER, PUNCTUATION, COMMENT, FUNCTION,
        ERROR, EOF
    }

    public static class Token {
        public int id;
        public TokenType type;
        public String lexeme;
        public int line;

        public Token(int id, TokenType type, String lexeme, int line) {
            this.id = id;
            this.type = type;
            this.lexeme = lexeme;
            this.line = line;
        }

        @Override
        public String toString() {
            return String.format("%-4d %-20s %-12s line %d", 
                id, lexeme.replace("\n", "\\n"), type, line);
        }
    }

    private String input;
    private int pos;
    private int line;
    private int length;
    private int tokenCounter = 0;
    private Set<String> seenLineNumbers = new HashSet<>();
    private Token pendingToken = null;
    private boolean afterDo = false;

    private static final String operatorChars = "+-*/^=";
    private static final String delimiterChars = ",;";
    private static final String punctuationChars = "()[]<>!#:";

    private static final Set<String> keywords = new HashSet<>(Arrays.asList(
        "ASK", "FOR", "DO", "QUIT", "SET", "TYPE", "COMMENT", "COMMENT:",
        "SUBROUTINE", "IF", "RETURN", "ERASE", "GO", "GOTO", "MODIFY", "WRITE"
    ));

    private static final Set<String> functions = new HashSet<>(Arrays.asList(
        "FSQT", "FABS", "FLOG", "FEXP", "FSIN", "FCOS", "FATN"
    ));

    public Lexer(String input) {
        this.input = input.replace("\r\n", "\n");
        this.pos = 0;
        this.line = 1;
        this.length = this.input.length();
    }

    private char currentChar() {
        return pos >= length ? '\0' : input.charAt(pos);
    }

    private void advance() {
        if (currentChar() == '\n') line++;
        pos++;
    }

    private char peek() {
        return (pos + 1 >= length) ? '\0' : input.charAt(pos + 1);
    }

    private boolean isAtEnd() {
        return pos >= length;
    }

    private void skipWhitespace() {
        while (!isAtEnd() && (currentChar() == ' ' || currentChar() == '\t')) {
            advance();
        }
    }

    private Token newToken(TokenType type, String lexeme, int line) {
        return new Token(++tokenCounter, type, lexeme, line);
    }

    private Token readLineNumber() {
        int start = pos;
        int startLine = line;
        
        while (Character.isDigit(currentChar())) advance();
        if (currentChar() != '.') {
            return newToken(TokenType.ERROR, "Invalid line number format", startLine);
        }
        advance();
        
        int minorDigits = 0;
        while (Character.isDigit(currentChar())) {
            advance();
            minorDigits++;
        }
        
        if (minorDigits != 2) {
            return newToken(TokenType.ERROR, "Minor part must have 2 digits", startLine);
        }
        
        String num = input.substring(start, pos);
        try {
            int major = Integer.parseInt(num.substring(0, num.indexOf('.')));
            int minor = Integer.parseInt(num.substring(num.indexOf('.') + 1));
            if (major < 1 || major > 31) throw new Exception();
            if (minor < 1 || minor > 99) throw new Exception();
        } catch (Exception e) {
            return newToken(TokenType.ERROR, "Line number out of range", startLine);
        }
        
        if (seenLineNumbers.contains(num)) {
            return newToken(TokenType.ERROR, "Duplicate line number: " + num, startLine);
        }
        seenLineNumbers.add(num);
        
        return newToken(TokenType.LINE_NUMBER, num, startLine);
    }

    private Token readNumber() {
        int start = pos;
        int startLine = line;
        boolean hasDot = false;
        boolean hasDigits = false;
        StringBuilder num = new StringBuilder();

        if (currentChar() == '.') {
            num.append("0"); 
            num.append(".");
            hasDot = true;
            advance();
        }

        while (!isAtEnd() && Character.isDigit(currentChar())) {
            num.append(currentChar());
            hasDigits = true;
            advance();
        }

        if (!isAtEnd() && currentChar() == '.' && !hasDot) {
            num.append(".");
            hasDot = true;
            advance();
            while (!isAtEnd() && Character.isDigit(currentChar())) {
                num.append(currentChar());
                hasDigits = true;
                advance();
            }
        }

        if (!isAtEnd() && currentChar() == '.') {
            while (!isAtEnd() && (Character.isDigit(currentChar()) || currentChar() == '.')) {
                advance();
            }
            String invalidNum = input.substring(start, pos);
            return newToken(TokenType.ERROR, "Multiple decimal points in number: " + invalidNum, startLine);
        }

        String lexeme = num.toString();

        if (!hasDigits && hasDot) {
            return newToken(TokenType.ERROR, "Expected digit after decimal point: " + lexeme, startLine);
        }
        if (lexeme.endsWith(".")) {
            return newToken(TokenType.ERROR, "Number cannot end with a dot: " + lexeme, startLine);
        }
        if (!hasDigits) {
            return newToken(TokenType.ERROR, "Invalid number format", startLine);
        }

        return newToken(TokenType.NUMBER, lexeme, startLine);
    }

    private Token readIdentifier() {
        int start = pos;
        int startLine = line;
        while (!isAtEnd() && (Character.isLetterOrDigit(currentChar()) || currentChar() == '_')) {
            advance();
        }
        String text = input.substring(start, pos);

        if (functions.contains(text.toUpperCase())) {
            afterDo = false;
            return newToken(TokenType.FUNCTION, text, startLine);
        }

        if (keywords.contains(text.toUpperCase())) {
            Token token = newToken(TokenType.KEYWORD, text, startLine);
            if (text.equalsIgnoreCase("DO")) {
                afterDo = true;
            } else {
                afterDo = false;
            }
            return token;
        }

        if (!text.isEmpty() && Character.toUpperCase(text.charAt(0)) == 'F') {
            afterDo = false;
            return newToken(TokenType.ERROR, "Variable starts with 'F'", startLine);
        }

        afterDo = false;
        return newToken(TokenType.IDENTIFIER, text, startLine);
    }

    private Token readString() {
        char quote = currentChar();
        advance();
        int start = pos;
        int startLine = line;

        while (!isAtEnd() && currentChar() != quote && currentChar() != '\n') {
            advance();
        }

        if (currentChar() != quote) {
            return newToken(TokenType.ERROR, "Unclosed string literal", startLine);
        }

        String value = input.substring(start, pos);
        advance();
        afterDo = false;
        return newToken(TokenType.STRING, value, startLine);
    }

    private Token readCommentLine() {
        int start = pos;
        int startLine = line;
        if (currentChar() == ':') {
            advance();
            skipWhitespace();
        }
        start = pos;
        while (!isAtEnd() && currentChar() != '\n') {
            advance();
        }
        String comment = input.substring(start, pos);
        afterDo = false;
        return newToken(TokenType.COMMENT, comment, startLine);
    }

    private boolean isLineNumberFormat(String lexeme) {
        if (!lexeme.matches("\\d*\\.?\\d+")) return false;
        try {
            String[] parts = lexeme.split("\\.");
            if (parts.length != 2) return false;
            int major = Integer.parseInt(parts[0].isEmpty() ? "0" : parts[0]);
            int minor = Integer.parseInt(parts[1]);
            if (major < 1 || major > 31) return false;
            if (minor < 0 || minor > 99) return false;
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public Token getNextToken() {
        if (pendingToken != null) {
            Token newToken = pendingToken;
            pendingToken = null;
            afterDo = false;
            return newToken;
        }

        skipWhitespace();
        if (isAtEnd()) return newToken(TokenType.EOF, "", line);
    
        char c = currentChar();
        
        if (pos == 0 || input.charAt(pos - 1) == '\n') {
            if (Character.isDigit(c)) {
                afterDo = false;
                return readLineNumber();
            } else if (c != '\n') {
                while (!isAtEnd() && currentChar() != '\n') advance();
                return newToken(TokenType.ERROR, "Missing line number", line);
            }
        }
        
        if (c == '\n') {
            advance();
            skipWhitespace();
            if (isAtEnd()) return newToken(TokenType.EOF, "", line);
            if (!Character.isDigit(currentChar())) {
                while (!isAtEnd() && currentChar() != '\n') advance();
                return newToken(TokenType.ERROR, "Missing line number", line);
            }
            afterDo = false;
            return readLineNumber();
        }
        
        if (Character.isDigit(c) || c == '.') {
            Token token = readNumber();
            if (afterDo && token.type == TokenType.NUMBER && isLineNumberFormat(token.lexeme)) {
                String[] parts = token.lexeme.split("\\.");
                int major = Integer.parseInt(parts[0].isEmpty() ? "0" : parts[0]);
                int minor = Integer.parseInt(parts[1]);
                String normalized = String.format("%02d.%02d", major, minor);
                token = newToken(TokenType.LINE_NUMBER, normalized, token.line);
            }
            afterDo = false;
            return token;
        }
        
        if (Character.isLetter(c)) {
            Token identifierToken = readIdentifier();
            if (identifierToken.type == TokenType.KEYWORD && 
                (identifierToken.lexeme.equalsIgnoreCase("COMMENT:") || 
                 identifierToken.lexeme.equalsIgnoreCase("COMMENT"))) {
                skipWhitespace();
                pendingToken = readCommentLine();
            }
            return identifierToken;
        }
        
        if (c == '"' || c == '\'') {
            return readString();
        }
        
        if (operatorChars.indexOf(c) >= 0) {
            Token token = newToken(TokenType.OPERATOR, String.valueOf(c), line);
            advance();
            afterDo = false;
            return token;
        }
        
        if (delimiterChars.indexOf(c) >= 0) {
            Token token = newToken(TokenType.DELIMITER, String.valueOf(c), line);
            advance();
            afterDo = false;
            return token;
        }
        
        if (punctuationChars.indexOf(c) >= 0) {
            Token token = newToken(TokenType.PUNCTUATION, String.valueOf(c), line);
            advance();
            afterDo = false;
            return token;
        }
    
        Token error = newToken(TokenType.ERROR, "Unexpected character: " + c, line);
        advance();
        afterDo = false;
        return error;
    }

    public List<Token> tokenize() {
        List<Token> tokens = new ArrayList<>();
        Token token;
        do {
            token = getNextToken();
            tokens.add(token);
        } while (token.type != TokenType.EOF);
        return tokens;
    }

    public static void main(String[] args) {
        String testProgram = 
            "01.10 ASK \"HOW MUCH MONEY DO YOU WANT TO BORROW ?\",PRINCIPAL\n" +
            "01.20 ASK \"FOR HOW MANY YEARS ?\",TERM\n" +
            "01.30 FOR RATE=4.0,.5,10;DO 2.0\n" +
            "01.40 QUIT\n" +
            "02.10 SET INTEREST=PRINCIPAL*(RATE/100)*TERM\n" +
            "02.20 TYPE \"RATE\",RATE,\"   \",\"INTEREST\",INTEREST,!\n" +
            "03.10 COMMENT: THIS IS A COMMENT LINE\n";
        Lexer lexer = new Lexer(testProgram);
        List<Token> tokens = lexer.tokenize();

        try (PrintWriter pwAll = new PrintWriter("output_all.txt");
             PrintWriter pwUnique = new PrintWriter("output_unique.txt")) {
            
            pwAll.println("ID\t Lexeme\t Type\t Line");
            for (Token t : tokens) {
                pwAll.println(t.toString());
            }

            Map<String, Token> unique = new LinkedHashMap<>();
            for (Token t : tokens) {
                String key = t.lexeme + t.type;
                if (!unique.containsKey(key)) {
                    unique.put(key, t);
                }
            }

            pwUnique.println("ID\t Lexeme\t Type\t Line");
            for (Token t : unique.values()) {
                pwUnique.println(t.toString());
            }

        } catch (IOException e) {
            System.err.println("Error writing files: " + e.getMessage());
        }
    }
}