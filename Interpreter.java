import java.util.*;

public class Interpreter {
    private List<Parser.ASTNode> statements;
    private List<String> lineNumbers;
    private Map<String, List<Parser.ASTNode>> groups;
    private Map<String, Double> symbolTable;
    private int pc; // Program counter
    private boolean running;
    private Scanner scanner;

    public Interpreter(Parser.ProgramNode program) {
        this.statements = program.statements;
        this.lineNumbers = program.lineNumbers;
        this.groups = new HashMap<>();
        for (int i = 0; i < lineNumbers.size(); i++) {
            String major = lineNumbers.get(i).split("\\.")[0];
            groups.computeIfAbsent(major, _ -> new ArrayList<>()).add(statements.get(i));
        }
        this.symbolTable = new HashMap<>();
        this.pc = 0;
        this.running = true;
        this.scanner = new Scanner(System.in);
    }

    public void execute() {
        while (running && pc < statements.size()) {
            executeStatement(statements.get(pc));
            pc++;
        }
        scanner.close();
    }

    private void executeStatement(Parser.ASTNode stmt) {
        if (stmt instanceof Parser.AskNode) {
            executeAsk((Parser.AskNode) stmt);
        } else if (stmt instanceof Parser.SetNode) {
            executeSet((Parser.SetNode) stmt);
        } else if (stmt instanceof Parser.TypeNode) {
            executeType((Parser.TypeNode) stmt);
        } else if (stmt instanceof Parser.DoNode) {
            executeDo((Parser.DoNode) stmt);
        } else if (stmt instanceof Parser.IfNode) {
            executeIf((Parser.IfNode) stmt);
        } else if (stmt instanceof Parser.ForLoopNode) {
            executeFor((Parser.ForLoopNode) stmt);
        } else if (stmt instanceof Parser.QuitNode) {
            running = false;
        } else {
            throw new RuntimeException("Unknown statement type: " + stmt);
        }
    }

    private void executeAsk(Parser.AskNode node) {
        System.out.print(node.prompt + " ");
        double value = scanner.nextDouble();
        symbolTable.put(node.variable.name, value);
    }

    private void executeSet(Parser.SetNode node) {
        double value = evaluate(node.expression);
        symbolTable.put(node.variable.name, value);
    }

    private void executeType(Parser.TypeNode node) {
        for (Parser.ASTNode arg : node.arguments) {
            if (arg instanceof Parser.StringNode) {
                System.out.print(((Parser.StringNode) arg).value);
            } else if (arg instanceof Parser.FormattingNode) {
                Parser.FormattingNode fmt = (Parser.FormattingNode) arg;
                if (fmt.type.equals("NEWLINE")) {
                    for (int i = 0; i < fmt.count; i++) {
                        System.out.println();
                    }
                } else if (fmt.type.equals("CARRIAGE_RETURN")) {
                    for (int i = 0; i < fmt.count; i++) {
                        System.out.print("\r");
                    }
                }
            } else if (arg instanceof Parser.FunctionCallNode) {
                double value = evaluate(arg);
                System.out.print(value);
            } else {
                double value = evaluate(arg);
                System.out.print(value);
            }
            System.out.print(" ");
        }
        System.out.println();
    }

    private void executeDo(Parser.DoNode node) {
        String major = getMajorFromLabel(node.label.value);
        List<Parser.ASTNode> group = groups.get(major);
        if (group != null) {
            for (Parser.ASTNode stmt : group) {
                executeStatement(stmt);
                if (!running) break;
            }
        }
    }

    private void executeIf(Parser.IfNode node) {
        double condition = evaluate(node.condition);
        String targetLabel;
        if (condition < 0) {
            targetLabel = node.label1.value;
        } else if (condition == 0) {
            targetLabel = node.label2.value;
        } else {
            targetLabel = node.label3.value;
        }
        int index = lineNumbers.indexOf(targetLabel);
        if (index != -1) {
            pc = index - 1; // Adjust pc to execute the target line next
        }
    }

    private void executeFor(Parser.ForLoopNode node) {
        double start = evaluate(node.start);
        double step = evaluate(node.step);
        double end = evaluate(node.end);
        String varName = node.variable.name;
        String major = getMajorFromLabel(node.label.value);
        List<Parser.ASTNode> group = groups.get(major);
        if (group == null) return;

        symbolTable.put(varName, start);
        double current = start;
        if (step > 0) {
            while (current <= end && running) {
                for (Parser.ASTNode stmt : group) {
                    executeStatement(stmt);
                    if (!running) return;
                }
                current += step;
                symbolTable.put(varName, current);
            }
        } else if (step < 0) {
            while (current >= end && running) {
                for (Parser.ASTNode stmt : group) {
                    executeStatement(stmt);
                    if (!running) return;
                }
                current += step;
                symbolTable.put(varName, current);
            }
        }
    }

    private double evaluate(Parser.ASTNode expr) {
        if (expr instanceof Parser.NumberNode) {
            return Double.parseDouble(((Parser.NumberNode) expr).value);
        } else if (expr instanceof Parser.IdentifierNode) {
            String name = ((Parser.IdentifierNode) expr).name;
            if (!symbolTable.containsKey(name)) {
                throw new RuntimeException("Undefined variable: " + name);
            }
            return symbolTable.get(name);
        } else if (expr instanceof Parser.BinaryOpNode) {
            Parser.BinaryOpNode binOp = (Parser.BinaryOpNode) expr;
            double left = evaluate(binOp.left);
            double right = evaluate(binOp.right);
            switch (binOp.operator) {
                case "+": return left + right;
                case "-": return left - right;
                case "*": return left * right;
                case "/":
                    if (right == 0) throw new RuntimeException("Division by zero");
                    return left / right;
                default: throw new RuntimeException("Unknown operator: " + binOp.operator);
            }
        } else if (expr instanceof Parser.FunctionCallNode) {
            Parser.FunctionCallNode funcCall = (Parser.FunctionCallNode) expr;
            double argValue = evaluate(funcCall.argument);
            switch (funcCall.functionName.toUpperCase()) {
                case "FSQT": return Math.sqrt(argValue);
                case "FABS": return Math.abs(argValue);
                case "FLOG": return Math.log(argValue);
                case "FEXP": return Math.exp(argValue);
                case "FSIN": return Math.sin(Math.toRadians(argValue));
                case "FCOS": return Math.cos(Math.toRadians(argValue));
                case "FATN": return Math.atan(argValue);
                default: throw new RuntimeException("Unknown function: " + funcCall.functionName);
            }
        }
        throw new RuntimeException("Invalid expression: " + expr);
    }

    private String getMajorFromLabel(String label) {
        String[] parts = label.split("\\.");
        int major = Integer.parseInt(parts[0]);
        return String.format("%02d", major);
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
        Parser.ProgramNode ast = parser.parseProgram();
        Interpreter interpreter = new Interpreter(ast);
        interpreter.execute();
    }
}