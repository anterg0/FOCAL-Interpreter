import java.util.*;

public class SemanticAnalyzer {
    private Parser.ProgramNode ast;
    private Map<String, String> symbolTable; 
    private Set<String> lineNumbers; 
    private List<String> errors; 

    public SemanticAnalyzer(Parser.ProgramNode ast) {
        this.ast = ast;
        this.symbolTable = new HashMap<>();
        this.lineNumbers = new HashSet<>(ast.lineNumbers);
        this.errors = new ArrayList<>();
    }

    public boolean analyze() {
        for (int i = 0; i < ast.statements.size(); i++) {
            Parser.ASTNode stmt = ast.statements.get(i);
            String lineNumber = ast.lineNumbers.get(i);
            analyzeStatement(stmt, lineNumber);
        }
        return errors.isEmpty();
    }

    public List<String> getErrors() {
        return errors;
    }

    public Map<String, String> getSymbolTable() {
        return symbolTable;
    }

    private void analyzeStatement(Parser.ASTNode stmt, String lineNumber) {
        if (stmt instanceof Parser.AskNode) {
            analyzeAsk((Parser.AskNode) stmt, lineNumber);
        } else if (stmt instanceof Parser.SetNode) {
            analyzeSet((Parser.SetNode) stmt, lineNumber);
        } else if (stmt instanceof Parser.ForLoopNode) {
            analyzeFor((Parser.ForLoopNode) stmt, lineNumber);
        } else if (stmt instanceof Parser.TypeNode) {
            analyzeType((Parser.TypeNode) stmt, lineNumber);
        } else if (stmt instanceof Parser.IfNode) {
            analyzeIf((Parser.IfNode) stmt, lineNumber);
        } else if (stmt instanceof Parser.DoNode) {
            analyzeDo((Parser.DoNode) stmt, lineNumber);
        } else if (stmt instanceof Parser.QuitNode) {
        } else {
            errors.add("Unknown statement at line " + lineNumber);
        }
    }

    private void analyzeAsk(Parser.AskNode node, String lineNumber) {
        String varName = node.variable.name;
        symbolTable.put(varName, "NUMBER"); 
    }

    private void analyzeSet(Parser.SetNode node, String lineNumber) {
        String varName = node.variable.name;
        String exprType = getExpressionType(node.expression, lineNumber);
        if (exprType == null) {
            errors.add("Invalid expression in SET at line " + lineNumber);
            return;
        }
        symbolTable.put(varName, exprType);
    }

    private void analyzeFor(Parser.ForLoopNode node, String lineNumber) {
        String startType = getExpressionType(node.start, lineNumber);
        String stepType = getExpressionType(node.step, lineNumber);
        String endType = getExpressionType(node.end, lineNumber);
        if (startType == null || !startType.equals("NUMBER")) {
            errors.add("FOR start expression must be NUMBER at line " + lineNumber);
        }
        if (stepType == null || !stepType.equals("NUMBER")) {
            errors.add("FOR step expression must be NUMBER at line " + lineNumber);
        }
        if (endType == null || !endType.equals("NUMBER")) {
            errors.add("FOR end expression must be NUMBER at line " + lineNumber);
        }
        String label = normalizeLineNumber(node.label.value);
        if (!isValidLineNumber(label)) {
            errors.add("Invalid line number " + node.label.value + " in FOR at line " + lineNumber);
        }
        symbolTable.put(node.variable.name, "NUMBER");
    }

    private void analyzeType(Parser.TypeNode node, String lineNumber) {
        for (Parser.ASTNode arg : node.arguments) {
            String argType = getExpressionType(arg, lineNumber);
            if (argType == null) {
                errors.add("Invalid argument in TYPE at line " + lineNumber);
            }
        }
    }

    private void analyzeIf(Parser.IfNode node, String lineNumber) {
        String condType = getExpressionType(node.condition, lineNumber);
        if (condType == null || !condType.equals("NUMBER")) {
            errors.add("IF condition must be NUMBER at line " + lineNumber);
        }
        String label1 = normalizeLineNumber(node.label1.value);
        String label2 = normalizeLineNumber(node.label2.value);
        String label3 = normalizeLineNumber(node.label3.value);
        if (!isValidLineNumber(label1)) {
            errors.add("Invalid line number " + node.label1.value + " in IF at line " + lineNumber);
        }
        if (!isValidLineNumber(label2)) {
            errors.add("Invalid line number " + node.label2.value + " in IF at line " + lineNumber);
        }
        if (!isValidLineNumber(label3)) {
            errors.add("Invalid line number " + node.label3.value + " in IF at line " + lineNumber);
        }
    }

    private void analyzeDo(Parser.DoNode node, String lineNumber) {
        String label = normalizeLineNumber(node.label.value);
        if (!isValidLineNumber(label)) {
            errors.add("Invalid line number " + node.label.value + " in DO at line " + lineNumber);
        }
    }

    private String getExpressionType(Parser.ASTNode expr, String lineNumber) {
        if (expr instanceof Parser.NumberNode) {
            return "NUMBER";
        } else if (expr instanceof Parser.StringNode) {
            return "STRING";
        } else if (expr instanceof Parser.IdentifierNode) {
            String varName = ((Parser.IdentifierNode) expr).name;
            if (!symbolTable.containsKey(varName)) {
                errors.add("Undefined variable " + varName + " at line " + lineNumber);
                return null;
            }
            return symbolTable.get(varName);
        } else if (expr instanceof Parser.BinaryOpNode) {
            Parser.BinaryOpNode binOp = (Parser.BinaryOpNode) expr;
            String leftType = getExpressionType(binOp.left, lineNumber);
            String rightType = getExpressionType(binOp.right, lineNumber);
            if (leftType == null || rightType == null) {
                return null;
            }
            if (!leftType.equals("NUMBER") || !rightType.equals("NUMBER")) {
                errors.add("Binary operation " + binOp.operator + " requires NUMBER operands at line " + lineNumber);
                return null;
            }
            return "NUMBER"; 
        } else if (expr instanceof Parser.FunctionCallNode) {
            Parser.FunctionCallNode funcCall = (Parser.FunctionCallNode) expr;
            String argType = getExpressionType(funcCall.argument, lineNumber);
            if (argType == null || !argType.equals("NUMBER")) {
                errors.add("Function " + funcCall.functionName + " requires NUMBER argument at line " + lineNumber);
                return null;
            }
            return "NUMBER"; // All FOCAL functions return NUMBER
        } else if (expr instanceof Parser.FormattingNode) {
            return "FORMATTING";
        }
        errors.add("Invalid expression type at line " + lineNumber);
        return null;
    }

    private String normalizeLineNumber(String lineNumber) {
        try {
            String[] parts = lineNumber.split("\\.");
            int major = Integer.parseInt(parts[0]);
            int minor = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
            return String.format("%02d.%02d", major, minor);
        } catch (NumberFormatException e) {
            return lineNumber; 
        }
    }

    private boolean isValidLineNumber(String normalizedLabel) {
        if (lineNumbers.contains(normalizedLabel)) {
            return true;
        }
        if (normalizedLabel.endsWith(".00")) {
            String majorPart = normalizedLabel.substring(0, 2); 
            for (String existingLine : lineNumbers) {
                if (existingLine.startsWith(majorPart + ".")) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void main(String[] args) {
        String testProgram = 
            "01.10 ASK \"HOW MUCH MONEY DO YOU WANT TO BORROW ?\",PRINCIPAL\n" +
            "01.20 ASK \"FOR HOW MANY YEARS ?\",TERM\n" +
            "01.30 FOR RATE=4.0,.5,10;DO 2.0\n" +
            "01.31 TYPE \"INTEREST: \", INTEREST\n" +
            "01.40 QUIT\n" +
            "02.10 SET INTEREST=PRINCIPAL*(RATE/100)*TERM\n" +
            "02.20 TYPE \"RATE\",RATE,\"   \",\"INTEREST\",INTEREST,!\n" +
            "03.10 COMMENT: THIS IS A COMMENT LINE\n";
        Lexer lexer = new Lexer(testProgram);
        List<Lexer.Token> tokens = lexer.tokenize();
        Parser parser = new Parser(tokens);
        Parser.ProgramNode ast = parser.parseProgram();
        
        SemanticAnalyzer analyzer = new SemanticAnalyzer(ast);
        boolean isValid = analyzer.analyze();
        
        System.out.println("Semantic Analysis Result: " + (isValid ? "Valid" : "Invalid"));
        if (!isValid) {
            System.out.println("Errors:");
            for (String error : analyzer.getErrors()) {
                System.out.println(error);
            }
        }
        System.out.println("Symbol Table:");
        for (Map.Entry<String, String> entry : analyzer.getSymbolTable().entrySet()) {
            System.out.println(entry.getKey() + ": " + entry.getValue());
        }
    }
}