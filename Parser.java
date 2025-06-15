import java.util.*;
import java.util.stream.Collectors;

public class Parser {
    private List<Lexer.Token> tokens;
    private int pos;
    private Lexer.Token currentToken;

    public Parser(List<Lexer.Token> tokens) {
        this.tokens = tokens;
        this.pos = 0;
        this.currentToken = tokens.get(0);
    }

    private void advance() {
        pos++;
        currentToken = pos < tokens.size() ? tokens.get(pos) : new Lexer.Token(0, Lexer.TokenType.EOF, "", currentToken.line);
    }

    private void expect(Lexer.TokenType type) {
        if (currentToken.type != type) {
            throw new RuntimeException("Syntax error at line " + currentToken.line + ": Expected " + type + ", got " + currentToken.type + " (" + currentToken.lexeme + ")");
        }
    }

    public ProgramNode parseProgram() {
        List<ASTNode> statements = new ArrayList<>();
        List<String> lineNumbers = new ArrayList<>();
        while (currentToken.type != Lexer.TokenType.EOF) {
            String lineNumber = currentToken.lexeme;
            ASTNode node = parseLine();
            if (node != null) {
                statements.add(node);
                lineNumbers.add(lineNumber);
            }
        }
        return new ProgramNode(statements, lineNumbers);
    }

    private ASTNode parseLine() {
        expect(Lexer.TokenType.LINE_NUMBER);
        String lineNumber = currentToken.lexeme;
        advance();
        if (currentToken.type == Lexer.TokenType.EOF || currentToken.type == Lexer.TokenType.LINE_NUMBER) {
            return null;
        }
        if (currentToken.type == Lexer.TokenType.KEYWORD) {
            ASTNode node;
            switch (currentToken.lexeme.toUpperCase()) {
                case "ASK":
                    node = parseAsk();
                    break;
                case "FOR":
                    node = parseFor();
                    break;
                case "SET":
                    node = parseSet();
                    break;
                case "TYPE":
                    node = parseType();
                    break;
                case "DO":
                    node = parseDo();
                    break;
                case "IF":
                    node = parseIf();
                    break;
                case "QUIT":
                    advance();
                    node = new QuitNode();
                    break;
                case "COMMENT":
                case "COMMENT:":
                    advance();
                    if (currentToken.type == Lexer.TokenType.COMMENT) {
                        advance();
                    }
                    node = null;
                    break;
                default:
                    throw new RuntimeException("Unknown keyword: " + currentToken.lexeme + " at line " + currentToken.line);
            }
            while (currentToken.type != Lexer.TokenType.EOF && 
                   currentToken.type != Lexer.TokenType.LINE_NUMBER) {
                advance();
            }
            return node;
        }
        throw new RuntimeException("Expected keyword, got " + currentToken.type + " at line " + currentToken.line);
    }

    private ASTNode parseAsk() {
        expect(Lexer.TokenType.KEYWORD); // "ASK"
        advance();
        String prompt = currentToken.lexeme;
        expect(Lexer.TokenType.STRING);
        advance();
        expect(Lexer.TokenType.DELIMITER); // ","
        advance();
        IdentifierNode var = new IdentifierNode(currentToken.lexeme);
        expect(Lexer.TokenType.IDENTIFIER);
        advance();
        return new AskNode(prompt, var);
    }

    private ASTNode parseFor() {
        expect(Lexer.TokenType.KEYWORD); // "FOR"
        advance();
        IdentifierNode var = new IdentifierNode(currentToken.lexeme);
        expect(Lexer.TokenType.IDENTIFIER);
        advance();
        expect(Lexer.TokenType.OPERATOR); // "="
        advance();
        ASTNode start = parseExpression();
        expect(Lexer.TokenType.DELIMITER); // ","
        advance();
        ASTNode step = parseExpression();
        expect(Lexer.TokenType.DELIMITER); // ","
        advance();
        ASTNode end = parseExpression();
        expect(Lexer.TokenType.DELIMITER); // ";"
        advance();
        expect(Lexer.TokenType.KEYWORD); // "DO"
        advance();
        LineNumberNode label = new LineNumberNode(currentToken.lexeme);
        expect(Lexer.TokenType.LINE_NUMBER);
        advance();
        return new ForLoopNode(var, start, step, end, label);
    }

    private ASTNode parseSet() {
        expect(Lexer.TokenType.KEYWORD); // "SET"
        advance();
        IdentifierNode var = new IdentifierNode(currentToken.lexeme);
        expect(Lexer.TokenType.IDENTIFIER);
        advance();
        expect(Lexer.TokenType.OPERATOR); // "="
        advance();
        ASTNode expr = parseExpression();
        return new SetNode(var, expr);
    }

    private ASTNode parseType() {
        expect(Lexer.TokenType.KEYWORD); // "TYPE"
        advance();
        List<ASTNode> args = new ArrayList<>();
        while (currentToken.type != Lexer.TokenType.EOF && 
               currentToken.type != Lexer.TokenType.LINE_NUMBER) {
            if (currentToken.type == Lexer.TokenType.STRING) {
                args.add(new StringNode(currentToken.lexeme));
                advance();
            } else if (currentToken.type == Lexer.TokenType.PUNCTUATION && 
                       (currentToken.lexeme.equals("!") || currentToken.lexeme.equals("#"))) {
                String symbol = currentToken.lexeme;
                int count = 0;
                while (currentToken.type == Lexer.TokenType.PUNCTUATION && 
                       currentToken.lexeme.equals(symbol)) {
                    count++;
                    advance();
                }
                String type = symbol.equals("!") ? "NEWLINE" : "CARRIAGE_RETURN";
                args.add(new FormattingNode(type, count));
            } else {
                args.add(parseExpression());
            }
            if (currentToken.type == Lexer.TokenType.DELIMITER && 
                currentToken.lexeme.equals(",")) {
                advance();
            } else if (currentToken.type != Lexer.TokenType.EOF && 
                       currentToken.type != Lexer.TokenType.LINE_NUMBER && 
                       !currentToken.lexeme.equals("!") && 
                       !currentToken.lexeme.equals("#")) {
                break;
            }
        }
        return new TypeNode(args);
    }

    private ASTNode parseDo() {
        expect(Lexer.TokenType.KEYWORD); // "DO"
        advance();
        LineNumberNode label = new LineNumberNode(currentToken.lexeme);
        expect(Lexer.TokenType.LINE_NUMBER);
        advance();
        return new DoNode(label);
    }

    private ASTNode parseIf() {
        expect(Lexer.TokenType.KEYWORD); // "IF"
        advance();
        expect(Lexer.TokenType.PUNCTUATION); // "("
        advance();
        ASTNode condition = parseExpression();
        expect(Lexer.TokenType.PUNCTUATION); // ")"
        advance();
        LineNumberNode label1 = new LineNumberNode(currentToken.lexeme);
        expect(Lexer.TokenType.NUMBER);
        advance();
        expect(Lexer.TokenType.DELIMITER); // ","
        advance();
        LineNumberNode label2 = new LineNumberNode(currentToken.lexeme);
        expect(Lexer.TokenType.NUMBER);
        advance();
        expect(Lexer.TokenType.DELIMITER); // ","
        advance();
        LineNumberNode label3 = new LineNumberNode(currentToken.lexeme);
        expect(Lexer.TokenType.NUMBER);
        advance();
        return new IfNode(condition, label1, label2, label3);
    }

    private ASTNode parseExpression() {
        ASTNode node = parseTerm();
        while (currentToken.type == Lexer.TokenType.OPERATOR && 
               (currentToken.lexeme.equals("+") || currentToken.lexeme.equals("-"))) {
            String op = currentToken.lexeme;
            advance();
            ASTNode right = parseTerm();
            node = new BinaryOpNode(op, node, right);
        }
        return node;
    }

    private ASTNode parseTerm() {
        ASTNode node = parseFactor();
        while (currentToken.type == Lexer.TokenType.OPERATOR && 
               (currentToken.lexeme.equals("*") || currentToken.lexeme.equals("/"))) {
            String op = currentToken.lexeme;
            advance();
            ASTNode right = parseFactor();
            node = new BinaryOpNode(op, node, right);
        }
        return node;
    }

    private ASTNode parseFactor() {
        if (currentToken.type == Lexer.TokenType.NUMBER) {
            String value = currentToken.lexeme;
            advance();
            return new NumberNode(value);
        }
        if (currentToken.type == Lexer.TokenType.IDENTIFIER) {
            String name = currentToken.lexeme;
            advance();
            return new IdentifierNode(name);
        }
        if (currentToken.type == Lexer.TokenType.FUNCTION) {
            String functionName = currentToken.lexeme;
            advance();
            expect(Lexer.TokenType.PUNCTUATION, "(");
            advance();
            ASTNode argument = parseExpression();
            expect(Lexer.TokenType.PUNCTUATION, ")");
            advance();
            return new FunctionCallNode(functionName, argument);
        }
        if (currentToken.type == Lexer.TokenType.PUNCTUATION && currentToken.lexeme.equals("(")) {
            advance();
            ASTNode expr = parseExpression();
            expect(Lexer.TokenType.PUNCTUATION, ")");
            advance();
            return expr;
        }
        throw new RuntimeException("Invalid expression at line " + currentToken.line);
    }

    private void expect(Lexer.TokenType type, String lexeme) {
        if (currentToken.type != type || !currentToken.lexeme.equals(lexeme)) {
            throw new RuntimeException("Expected '" + lexeme + "' at line " + currentToken.line);
        }
    }

    // AST Node Classes
    public static abstract class ASTNode {
        public abstract String toString();
        public abstract void printTree(int level);
        
        protected String indent(int level) {
            return "  ".repeat(level);
        }
    }

    public static class FormattingNode extends ASTNode {
        String type; // "NEWLINE" or "CARRIAGE_RETURN"
        int count;

        public FormattingNode(String type, int count) {
            this.type = type;
            this.count = count;
        }

        @Override
        public String toString() {
            return type + " x" + count;
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "FormattingNode: " + type + " x" + count);
        }
    }

    public static class FunctionCallNode extends ASTNode {
        String functionName;
        ASTNode argument;

        public FunctionCallNode(String functionName, ASTNode argument) {
            this.functionName = functionName;
            this.argument = argument;
        }

        @Override
        public String toString() {
            return functionName + "(" + argument + ")";
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "FunctionCallNode: " + functionName);
            System.out.println(indent(level + 1) + "|-- Argument:");
            argument.printTree(level + 2);
        }
    }

    public static class ProgramNode extends ASTNode {
        List<ASTNode> statements;
        List<String> lineNumbers;

        public ProgramNode(List<ASTNode> statements, List<String> lineNumbers) {
            this.statements = statements;
            this.lineNumbers = lineNumbers;
        }

        @Override
        public String toString() {
            return statements.stream().map(ASTNode::toString).collect(Collectors.joining("\n"));
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "ProgramNode");
            for (int i = 0; i < statements.size(); i++) {
                System.out.println(indent(level + 1) + "|-- Statement [Line " + lineNumbers.get(i) + "]:");
                statements.get(i).printTree(level + 2);
            }
        }
    }

    public static class AskNode extends ASTNode {
        String prompt;
        IdentifierNode variable;

        public AskNode(String prompt, IdentifierNode variable) {
            this.prompt = prompt;
            this.variable = variable;
        }

        @Override
        public String toString() {
            return "ASK \"" + prompt + "\", " + variable;
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "AskNode");
            System.out.println(indent(level + 1) + "|-- Prompt: \"" + prompt + "\"");
            System.out.println(indent(level + 1) + "|-- Variable:");
            variable.printTree(level + 2);
        }
    }

    public static class ForLoopNode extends ASTNode {
        IdentifierNode variable;
        ASTNode start, step, end;
        LineNumberNode label;

        public ForLoopNode(IdentifierNode variable, ASTNode start, ASTNode step, ASTNode end, LineNumberNode label) {
            this.variable = variable;
            this.start = start;
            this.step = step;
            this.end = end;
            this.label = label;
        }

        @Override
        public String toString() {
            return "FOR " + variable + "=" + start + "," + step + "," + end + ";DO " + label;
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "ForLoopNode");
            System.out.println(indent(level + 1) + "|-- Variable:");
            variable.printTree(level + 2);
            System.out.println(indent(level + 1) + "|-- Start:");
            start.printTree(level + 2);
            System.out.println(indent(level + 1) + "|-- Step:");
            step.printTree(level + 2);
            System.out.println(indent(level + 1) + "|-- End:");
            end.printTree(level + 2);
            System.out.println(indent(level + 1) + "|-- Label:");
            label.printTree(level + 2);
        }
    }

    public static class SetNode extends ASTNode {
        IdentifierNode variable;
        ASTNode expression;

        public SetNode(IdentifierNode variable, ASTNode expression) {
            this.variable = variable;
            this.expression = expression;
        }

        @Override
        public String toString() {
            return "SET " + variable + "=" + expression;
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "SetNode");
            System.out.println(indent(level + 1) + "|-- Variable:");
            variable.printTree(level + 2);
            System.out.println(indent(level + 1) + "|-- Expression:");
            expression.printTree(level + 2);
        }
    }

    public static class TypeNode extends ASTNode {
        List<ASTNode> arguments;

        public TypeNode(List<ASTNode> arguments) {
            this.arguments = arguments;
        }

        @Override
        public String toString() {
            return "TYPE " + arguments.stream().map(Object::toString).collect(Collectors.joining(", "));
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "TypeNode");
            System.out.println(indent(level + 1) + "|-- Arguments:");
            for (ASTNode arg : arguments) {
                arg.printTree(level + 2);
            }
        }
    }

    public static class DoNode extends ASTNode {
        LineNumberNode label;

        public DoNode(LineNumberNode label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return "DO " + label;
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "DoNode");
            System.out.println(indent(level + 1) + "|-- Label:");
            label.printTree(level + 2);
        }
    }

    public static class IfNode extends ASTNode {
        ASTNode condition;
        LineNumberNode label1, label2, label3;

        public IfNode(ASTNode condition, LineNumberNode label1, LineNumberNode label2, LineNumberNode label3) {
            this.condition = condition;
            this.label1 = label1;
            this.label2 = label2;
            this.label3 = label3;
        }

        @Override
        public String toString() {
            return "IF " + condition + ", " + label1 + ", " + label2 + ", " + label3;
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "IfNode");
            System.out.println(indent(level + 1) + "|-- Condition:");
            condition.printTree(level + 2);
            System.out.println(indent(level + 1) + "|-- Label1:");
            label1.printTree(level + 2);
            System.out.println(indent(level + 1) + "|-- Label2:");
            label2.printTree(level + 2);
            System.out.println(indent(level + 1) + "|-- Label3:");
            label3.printTree(level + 2);
        }
    }

    public static class QuitNode extends ASTNode {
        @Override
        public String toString() {
            return "QUIT";
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "QuitNode");
        }
    }

    public static class IdentifierNode extends ASTNode {
        String name;

        public IdentifierNode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "IdentifierNode: " + name);
        }
    }

    public static class NumberNode extends ASTNode {
        String value;

        public NumberNode(String value) {
            this.value = value;
        }

        @Override
        public String toString() {
            return value;
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "NumberNode: " + value);
        }
    }

    public static class StringNode extends ASTNode {
        String value;

        public StringNode(String value) {
            this.value = value;
        }

        @Override
        public String toString() {
            return "\"" + value + "\"";
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "StringNode: \"" + value + "\"");
        }
    }

    public static class LineNumberNode extends ASTNode {
        String value;

        public LineNumberNode(String value) {
            this.value = value;
        }

        @Override
        public String toString() {
            return value;
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "LineNumberNode: " + value);
        }
    }

    public static class BinaryOpNode extends ASTNode {
        String operator;
        ASTNode left, right;

        public BinaryOpNode(String operator, ASTNode left, ASTNode right) {
            this.operator = operator;
            this.left = left;
            this.right = right;
        }

        @Override
        public String toString() {
            return "(" + left + " " + operator + " " + right + ")";
        }

        @Override
        public void printTree(int level) {
            System.out.println(indent(level) + "BinaryOpNode: " + operator);
            System.out.println(indent(level + 1) + "|-- Left:");
            left.printTree(level + 2);
            System.out.println(indent(level + 1) + "|-- Right:");
            right.printTree(level + 2);
        }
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
        List<Lexer.Token> tokens = lexer.tokenize();
        Parser parser = new Parser(tokens);
        ProgramNode ast = parser.parseProgram();
        System.out.println("AST Tree:");
        ast.printTree(0);
        System.out.println("\nAST Linear Representation:");
        System.out.println(ast.toString());
    }
}