import java.util.*;

abstract class ASTNode {
    public abstract String toString();
    public abstract void printTree(int level);
    
    protected String indent(int level) {
        return "  ".repeat(level);
    }
}

class LineNumberNode extends ASTNode {
    String number;
    public LineNumberNode(String number) { this.number = number; }
    @Override public String toString() { return number; }
    @Override public void printTree(int level) {
        System.out.println(indent(level) + "LineNumberNode: " + number);
    }
}

class IdentifierNode extends ASTNode {
    String name;
    public IdentifierNode(String name) { this.name = name; }
    @Override public String toString() { return name; }
    @Override public void printTree(int level) {
        System.out.println(indent(level) + "IdentifierNode: " + name);
    }
}

class NumberNode extends ASTNode {
    String value;
    public NumberNode(String value) { this.value = value; }
    @Override public String toString() { return value; }
    @Override public void printTree(int level) {
        System.out.println(indent(level) + "NumberNode: " + value);
    }
}

class StringNode extends ASTNode {
    String value;
    public StringNode(String value) { this.value = value; }
    @Override public String toString() { return "\"" + value + "\""; }
    @Override public void printTree(int level) {
        System.out.println(indent(level) + "StringNode: \"" + value + "\"");
    }
}

class BinaryOperationNode extends ASTNode {
    String operator;
    ASTNode left;
    ASTNode right;
    public BinaryOperationNode(String operator, ASTNode left, ASTNode right) {
        this.operator = operator;
        this.left = left;
        this.right = right;
    }
    @Override public String toString() { 
        return "(" + operator + " " + left + " " + right + ")"; 
    }
    @Override public void printTree(int level) {
        System.out.println(indent(level) + "BinaryOperationNode: " + operator);
        System.out.println(indent(level + 1) + "|-- Left:");
        left.printTree(level + 2);
        System.out.println(indent(level + 1) + "|-- Right:");
        right.printTree(level + 2);
    }
}

class AssignmentNode extends ASTNode {
    IdentifierNode target;
    ASTNode expression;
    public AssignmentNode(IdentifierNode target, ASTNode expression) {
        this.target = target;
        this.expression = expression;
    }
    @Override public String toString() { 
        return "(SET " + target + " " + expression + ")"; 
    }
    @Override public void printTree(int level) {
        System.out.println(indent(level) + "AssignmentNode");
        System.out.println(indent(level + 1) + "|-- Target:");
        target.printTree(level + 2);
        System.out.println(indent(level + 1) + "|-- Expression:");
        expression.printTree(level + 2);
    }
}

class ForLoopNode extends ASTNode {
    IdentifierNode variable;
    ASTNode start, step, end;
    LineNumberNode doLabel;
    public ForLoopNode(IdentifierNode var, ASTNode start, ASTNode step, 
                      ASTNode end, LineNumberNode label) {
        this.variable = var;
        this.start = start;
        this.step = step;
        this.end = end;
        this.doLabel = label;
    }
    @Override public String toString() { 
        return "(FOR " + variable + " " + start + " " + step + " " + end + " DO " + doLabel + ")"; 
    }
    @Override public void printTree(int level) {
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
        doLabel.printTree(level + 2);
    }
}

class AskNode extends ASTNode {
    StringNode prompt;
    IdentifierNode variable;
    public AskNode(StringNode prompt, IdentifierNode var) { 
        this.prompt = prompt; 
        this.variable = var;
    }
    @Override public String toString() { 
        return "(ASK " + prompt + " " + variable + ")"; 
    }
    @Override public void printTree(int level) {
        System.out.println(indent(level) + "AskNode");
        System.out.println(indent(level + 1) + "|-- Prompt:");
        prompt.printTree(level + 2);
        System.out.println(indent(level + 1) + "|-- Variable:");
        variable.printTree(level + 2);
    }
}

class TypeNode extends ASTNode {
    List<ASTNode> parts;
    public TypeNode(List<ASTNode> parts) { this.parts = parts; }
    @Override public String toString() { 
        return "(TYPE " + parts.stream().map(Object::toString).reduce("", (a, b) -> a + " " + b) + ")"; 
    }
    @Override public void printTree(int level) {
        System.out.println(indent(level) + "TypeNode");
        System.out.println(indent(level + 1) + "|-- Parts:");
        for (ASTNode part : parts) {
            part.printTree(level + 2);
        }
    }
}

class FormattingNode extends ASTNode {
    String type; // "NEWLINE" or "CARRIAGE_RETURN"
    int count;   // Number of repetitions
    public FormattingNode(String type, int count) {
        this.type = type;
        this.count = count;
    }
    @Override public String toString() {
        return type + " x" + count;
    }
    @Override public void printTree(int level) {
        System.out.println(indent(level) + "FormattingNode: " + type + " x" + count);
    }
}

class DoNode extends ASTNode {
    LineNumberNode label;
    public DoNode(LineNumberNode label) { this.label = label; }
    @Override public String toString() { return "(DO " + label + ")"; }
    @Override public void printTree(int level) {
        System.out.println(indent(level) + "DoNode");
        System.out.println(indent(level + 1) + "|-- Label:");
        label.printTree(level + 2);
    }
}

class QuitNode extends ASTNode {
    @Override public String toString() { return "(QUIT)"; }
    @Override public void printTree(int level) {
        System.out.println(indent(level) + "QuitNode");
    }
}

class IfNode extends ASTNode {
    ASTNode condition;
    LineNumberNode label;
    public IfNode(ASTNode condition, LineNumberNode label) {
        this.condition = condition;
        this.label = label;
    }
    @Override public String toString() { 
        return "(IF " + condition + " DO " + label + ")"; 
    }
    @Override public void printTree(int level) {
        System.out.println(indent(level) + "IfNode");
        System.out.println(indent(level + 1) + "|-- Condition:");
        condition.printTree(level + 2);
        System.out.println(indent(level + 1) + "|-- Label:");
        label.printTree(level + 2);
    }
}