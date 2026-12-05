package backend.compiler;

import java.util.Set;

/** Source-language type and operator rules. */
final class TypeRules
{
    private TypeRules() { }

    /** Source types that may initialize or receive a value of expectedType. */
    static Set<String> allowedSourceTypes(String expectedType)
    {
        return switch (expectedType) {
            case "int" -> Set.of("int");
            case "bool" -> Set.of("bool");
            case "Pitch", "Duration", "Instrument", "Chord", "Volume" ->
                Set.of(expectedType, "int");
            default -> Set.of();
        };
    }

    static String unaryResultType(String operator, String operand)
    {
        if (operator.equals("!") && operand.equals("bool")) return "bool";
        if (operator.equals("-") && operand.equals("int")) return "int";
        return "?";
    }

    static String arithmeticResultType(String left, String operator, String right)
    {
        if (left.equals("?") || right.equals("?")) return "?";

        if (left.equals("int") && right.equals("int")
                && Set.of("+", "-", "*", "/", "%").contains(operator)) {
            return "int";
        }

        if (left.equals("Pitch")) {
            if ((operator.equals("+") || operator.equals("-"))
                    && right.equals("int")) return "Pitch";
            if (operator.equals("-") && right.equals("Pitch")) return "int";
            return "?";
        }

        if (left.equals("int") && right.equals("Pitch")
                && operator.equals("+")) return "Pitch";

        if (left.equals("Duration")) {
            if ((operator.equals("+") || operator.equals("-"))
                    && (right.equals("Duration") || right.equals("int"))) {
                return "Duration";
            }
            if ((operator.equals("*") || operator.equals("/"))
                    && right.equals("int")) return "Duration";
            if (operator.equals("/") && right.equals("Duration")) return "int";
            return "?";
        }

        if (left.equals("int") && right.equals("Duration")
                && operator.equals("*")) return "Duration";

        if (left.equals("Chord")
                && (operator.equals("+") || operator.equals("-"))
                && right.equals("int")) return "Chord";

        return "?";
    }

    static String comparisonResultType(String left, String operator, String right)
    {
        if (left.equals("?") || right.equals("?")) return "?";

        boolean ordering = Set.of("<", "<=", ">", ">=").contains(operator);
        boolean equality = Set.of("==", "!=").contains(operator);

        if (ordering) {
            if (isOrderedType(left) && left.equals(right)) return "bool";
            if (isMusicScalar(left) && right.equals("int")) return "bool";
            if (left.equals("int") && isMusicScalar(right)) return "bool";
            return "?";
        }

        if (equality) {
            if (left.equals(right)) return "bool";
            if (isMusicScalar(left) && right.equals("int")) return "bool";
            if (left.equals("int") && isMusicScalar(right)) return "bool";
        }

        return "?";
    }

    static String logicalResultType(String left, String operator, String right)
    {
        if ((operator.equals("&&") || operator.equals("||"))
                && left.equals("bool") && right.equals("bool")) {
            return "bool";
        }
        return "?";
    }

    private static boolean isOrderedType(String type)
    {
        return type.equals("int")
            || type.equals("Pitch")
            || type.equals("Duration")
            || type.equals("Chord");
    }

    private static boolean isMusicScalar(String type)
    {
        return type.equals("Pitch")
            || type.equals("Duration")
            || type.equals("Instrument")
            || type.equals("Chord")
            || type.equals("Volume");
    }
}
