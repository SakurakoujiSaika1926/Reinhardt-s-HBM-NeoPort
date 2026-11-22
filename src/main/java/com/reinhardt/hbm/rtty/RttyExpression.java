package com.reinhardt.hbm.rtty;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Locale;
import java.util.Stack;

/** Expression evaluator matching the 1.7.10 RoR relay's Calculator syntax. */
public final class RttyExpression {
    private static int factorialCurrentN;

    private RttyExpression() {
    }

    public static double evaluateExpression(String input) {
        if (input.contains("^")) input = preEvaluatePower(input);

        char[] tokens = input.toCharArray();
        Stack<Double> values = new Stack<>();
        Stack<String> operators = new Stack<>();

        for (int i = 0; i < tokens.length; i++) {
            if (tokens[i] == ' ') continue;

            if (tokens[i] >= '0' && tokens[i] <= '9' || tokens[i] == '.'
                    || (tokens[i] == '-' && (i == 0 || "+-*/%^(".contains(String.valueOf(tokens[i - 1]))))) {
                StringBuilder buffer = new StringBuilder();
                if (tokens[i] == '-') {
                    buffer.append('-');
                    i++;
                }
                while (i < tokens.length && (tokens[i] >= '0' && tokens[i] <= '9' || tokens[i] == '.')) {
                    buffer.append(tokens[i++]);
                }
                values.push(Double.parseDouble(buffer.toString()));
                i--;
            } else if (tokens[i] == '(') {
                operators.push(Character.toString(tokens[i]));
            } else if (tokens[i] == ')') {
                while (!operators.isEmpty() && operators.peek().charAt(0) != '(') {
                    values.push(evaluateOperator(operators.pop().charAt(0), values.pop(), values.pop()));
                }
                operators.pop();
                if (!operators.isEmpty() && operators.peek().length() > 1) {
                    values.push(evaluateFunction(operators.pop(), values.pop()));
                }
            } else if (tokens[i] == '+' || tokens[i] == '-' || tokens[i] == '*' || tokens[i] == '/'
                    || tokens[i] == '%' || tokens[i] == '^') {
                while (!operators.isEmpty() && hasPrecedence(String.valueOf(tokens[i]), operators.peek())) {
                    values.push(evaluateOperator(operators.pop().charAt(0), values.pop(), values.pop()));
                }
                operators.push(Character.toString(tokens[i]));
            } else if (tokens[i] == '!') {
                values.push((double) factorial((int) Math.round(values.pop())));
            } else if (tokens[i] >= 'A' && tokens[i] <= 'Z' || tokens[i] >= 'a' && tokens[i] <= 'z') {
                StringBuilder characters = new StringBuilder();
                while (i < tokens.length && (tokens[i] >= 'A' && tokens[i] <= 'Z'
                        || tokens[i] >= 'a' && tokens[i] <= 'z')) {
                    characters.append(tokens[i++]);
                }
                String function = characters.toString();
                if (function.equalsIgnoreCase("pi")) values.push(Math.PI);
                else if (function.equalsIgnoreCase("e")) values.push(Math.E);
                else operators.push(function.toLowerCase(Locale.ROOT));
                i--;
            }
        }

        while (!operators.empty()) {
            values.push(evaluateOperator(operators.pop().charAt(0), values.pop(), values.pop()));
        }
        return values.pop();
    }

    private static double evaluateOperator(char operator, double x, double y) {
        return switch (operator) {
            case '+' -> y + x;
            case '-' -> y - x;
            case '*' -> y * x;
            case '/' -> y / x;
            case '%' -> y % x;
            case '^' -> Math.pow(y, x);
            default -> 0.0D;
        };
    }

    private static double evaluateFunction(String function, double x) {
        return switch (function) {
            case "sqrt" -> Math.sqrt(x);
            case "sin" -> Math.sin(x);
            case "cos" -> Math.cos(x);
            case "tan" -> Math.tan(x);
            case "asin" -> Math.asin(x);
            case "acos" -> Math.acos(x);
            case "atan" -> Math.atan(x);
            case "log" -> Math.log10(x);
            case "ln" -> Math.log(x);
            case "ceil" -> Math.ceil(x);
            case "floor" -> Math.floor(x);
            case "round" -> Math.round(x);
            default -> 0.0D;
        };
    }

    private static boolean hasPrecedence(String first, String second) {
        if (second.length() > 1) return false;

        char firstChar = first.charAt(0);
        char secondChar = second.charAt(0);
        if (secondChar == '(' || secondChar == ')') return false;
        return (firstChar != '*' && firstChar != '/' && firstChar != '%' && firstChar != '^')
                || (secondChar != '+' && secondChar != '-');
    }

    private static String preEvaluatePower(String input) {
        do {
            int powerOperatorIndex = input.lastIndexOf('^');

            boolean previousTokenIsParentheses = input.charAt(powerOperatorIndex - 1) == ')';
            int parenthesesDepth = previousTokenIsParentheses ? 1 : 0;
            int baseExpressionStart = previousTokenIsParentheses ? powerOperatorIndex - 2 : powerOperatorIndex - 1;
            baseLoop:
            for (; baseExpressionStart >= 0; baseExpressionStart--) {
                switch (input.charAt(baseExpressionStart)) {
                    case ')':
                        if (previousTokenIsParentheses) parenthesesDepth++;
                        else break baseLoop;
                        break;
                    case '(':
                        if (previousTokenIsParentheses && parenthesesDepth > 0) parenthesesDepth--;
                        else break baseLoop;
                        break;
                    case '+':
                    case '-':
                    case '*':
                    case '/':
                    case '^':
                        if (parenthesesDepth == 0) break baseLoop;
                        break;
                    default:
                        break;
                }
            }
            baseExpressionStart++;
            if (parenthesesDepth > 0) throw new IllegalArgumentException("Incomplete parentheses");

            boolean nextTokenIsParentheses = input.charAt(powerOperatorIndex + 1) == '(';
            parenthesesDepth = nextTokenIsParentheses ? 1 : 0;
            int exponentExpressionEnd = nextTokenIsParentheses ? powerOperatorIndex + 2 : powerOperatorIndex + 1;
            exponentLoop:
            for (; exponentExpressionEnd < input.length(); exponentExpressionEnd++) {
                switch (input.charAt(exponentExpressionEnd)) {
                    case '(':
                        if (nextTokenIsParentheses) parenthesesDepth++;
                        else break exponentLoop;
                        break;
                    case ')':
                        if (nextTokenIsParentheses && parenthesesDepth > 0) parenthesesDepth--;
                        else break exponentLoop;
                        break;
                    case '+':
                    case '-':
                    case '*':
                    case '/':
                    case '^':
                        if (parenthesesDepth == 0) break exponentLoop;
                        break;
                    default:
                        break;
                }
            }
            if (parenthesesDepth > 0) throw new IllegalArgumentException("Incomplete parentheses");

            double base = evaluateExpression(input.substring(baseExpressionStart, powerOperatorIndex));
            double exponent = evaluateExpression(input.substring(powerOperatorIndex + 1, exponentExpressionEnd));
            double result = Math.pow(base, exponent);
            input = input.substring(0, baseExpressionStart)
                    + new BigDecimal(result, MathContext.DECIMAL64).toPlainString()
                    + input.substring(exponentExpressionEnd);
        } while (input.contains("^"));

        return input;
    }

    private static int factorial(int input) {
        if (input < 0) throw new IllegalArgumentException("Factorial needs n >= 0");
        if (input < 2) return 1;
        int product = 1;
        int result = 1;
        factorialCurrentN = 1;
        int highWater = 0;
        int shift = 0;
        int high = 1;
        int log2 = log2(input);
        while (highWater != input) {
            shift += highWater;
            highWater = input >> log2--;
            int previousHigh = high;
            high = (highWater - 1) | 1;
            int length = (high - previousHigh) / 2;
            if (length > 0) {
                product *= factorialProduct(length);
                result *= product;
            }
        }
        return result << shift;
    }

    private static int factorialProduct(int input) {
        int middle = input / 2;
        if (middle == 0) return factorialCurrentN += 2;
        if (input == 2) return (factorialCurrentN += 2) * (factorialCurrentN += 2);
        return factorialProduct(input - middle) * factorialProduct(middle);
    }

    private static int log2(int input) {
        int log = 0;
        if ((input & 0xffff0000) != 0) {
            input >>>= 16;
            log = 16;
        }
        if (input >= 256) {
            input >>>= 8;
            log += 8;
        }
        if (input >= 16) {
            input >>>= 4;
            log += 4;
        }
        if (input >= 4) {
            input >>>= 2;
            log += 2;
        }
        return log + (input >>> 1);
    }
}
