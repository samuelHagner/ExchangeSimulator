package engine.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Parses persisted orders, trade history, and new-order request bodies from
 * JSON to Java objects. Also used by Orders to serialize new-order requests to JSON.
 */
public final class OrdersJsonParser {
    private final String json;
    private int index;

    /**
     * Creates a parser positioned at the beginning of the supplied JSON text.
     *
     * @param json JSON text to parse
     */
    private OrdersJsonParser(String json) {
        this.json = json;
    }

    /**
     * Parses a JSON array of persisted orders.
     *
     * @param json JSON array containing persisted orders
     * @return the parsed orders, or an empty list for blank input
     */
    static List<Order> parse(String json) {
        return new OrdersJsonParser(json).parseOrders();
    }

    /**
     * Parses one new-order request, rejecting any content after the JSON object.
     *
     * @param json JSON object describing a new order
     * @return the parsed order
     * @throws IllegalArgumentException if the JSON is malformed or has trailing content
     */
    public static Order parseNewOrder(String json) {
        OrdersJsonParser parser = new OrdersJsonParser(json);
        parser.skipWhitespace();
        Order order = parser.parseNewOrder();
        parser.skipWhitespace();
        if (parser.index != json.length()) {
            throw parser.error("Unexpected content after order");
        }
        return order;
    }

    /**
     * Parses a JSON array of trades, returning an empty list for blank input.
     *
     * @param json JSON array containing trades
     * @return the parsed Trade objects, or an empty list for blank input
     * @throws IllegalArgumentException if the JSON is malformed or has trailing content
     */
    public static List<Trade> parseTrades(String json) {
        OrdersJsonParser parser = new OrdersJsonParser(json);
        List<Trade> trades = new ArrayList<>();
        parser.skipWhitespace();
        if (parser.index == json.length()) {
            return trades;
        }
        parser.expect('[');
        parser.skipWhitespace();
        if (!parser.consume(']')) {
            do {
                parser.skipWhitespace();
                trades.add(toTrade(parser.parseOrderFields()));
                parser.skipWhitespace();
            } while (parser.consume(','));
            parser.expect(']');
        }
        parser.skipWhitespace();
        if (parser.index != json.length()) {
            throw parser.error("Unexpected content after trades array");
        }
        return trades;
    }

    /**
     * Converts parsed trade fields into a {@link Trade}.
     *
     * @param fields parsed trade fields
     * @return the trade represented by the fields
     */
    private static Trade toTrade(Map<String, Value> fields) {
        return new Trade(
                UUID.fromString(stringField(fields, "trade_id")),
                stringField(fields, "symbol"),
                Double.parseDouble(numberField(fields, "price")),
                Integer.parseInt(numberField(fields, "quantity")),
                UUID.fromString(stringField(fields, "buy_order_id")),
                Integer.parseInt(numberField(fields, "buy_account_id")),
                UUID.fromString(stringField(fields, "sell_order_id")),
                Integer.parseInt(numberField(fields, "sell_account_id")),
                Instant.parse(stringField(fields, "timestamp")),
                Integer.parseInt(numberField(fields, "remaining_quantity")));
    }

    /**
     * Parses the complete JSON array of persisted orders.
     *
     * @return the parsed orders, or an empty list for blank input
     */
    private List<Order> parseOrders() {
        List<Order> orders = new ArrayList<>();
        skipWhitespace();
        if (index == json.length()) {
            return orders;
        }
        expect('[');
        skipWhitespace();
        if (!consume(']')) {
            do {
                skipWhitespace();
                orders.add(parseOrder());
                skipWhitespace();
            } while (consume(','));
            expect(']');
        }
        skipWhitespace();
        if (index != json.length()) {
            throw error("Unexpected content after orders array");
        }
        return orders;
    }

    /**
     * Converts the next persisted-order object into an {@link Order}.
     *
     * @return the parsed order
     */
    private Order parseOrder() {
        Map<String, Value> fields = parseOrderFields();
        return new Order(
                UUID.fromString(stringField(fields, "order_id")),
                Integer.parseInt(numberField(fields, "account_id")),
                stringField(fields, "symbol"),
                Order.Side.valueOf(stringField(fields, "side").toUpperCase(Locale.ROOT)),
                Double.parseDouble(numberField(fields, "price")),
                Integer.parseInt(numberField(fields, "quantity")),
                Integer.parseInt(numberField(fields, "remaining_quantity")),
                Instant.parse(stringField(fields, "timestamp")));
    }

    /**
     * Parses a new-order object and supplies service-generated defaults where needed.
     *
     * @return the parsed order
     */
    private Order parseNewOrder() {
        Map<String, Value> fields = parseOrderFields();
        int quantity = Integer.parseInt(numberField(fields, "quantity"));
        // The caller names the request. The service names the order.
        UUID requestId = UUID.fromString(stringField(fields, "request_id"));
        UUID orderId = UUID.randomUUID();
        Value remainingQuantity = fields.get("remaining_quantity");
        Value timestamp = fields.get("timestamp");
        return new Order(
                orderId,
                Integer.parseInt(numberField(fields, "account_id")),
                stringField(fields, "symbol"),
                Order.Side.valueOf(stringField(fields, "side").toUpperCase(Locale.ROOT)),
                Double.parseDouble(numberField(fields, "price")),
                quantity,
                remainingQuantity == null ? quantity : Integer.parseInt(numberValue(remainingQuantity, "remaining_quantity")),
                timestamp == null ? Instant.now() : Instant.parse(stringValue(timestamp, "timestamp")), requestId);
    }

    /**
     * Parses one JSON object into a map of field names and typed values.
     *
     * @return the parsed object fields
     */
    private Map<String, Value> parseOrderFields() {
        Map<String, Value> fields = new HashMap<>();
        expect('{');
        skipWhitespace();
        if (!consume('}')) {
            do {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                skipWhitespace();
                if (fields.putIfAbsent(key, parseValue()) != null) {
                    throw error("Duplicate field: " + key);
                }
                skipWhitespace();
            } while (consume(','));
            expect('}');
        }
        return fields;
    }

    /**
     * Parses the next JSON string or numeric value.
     *
     * @return the parsed value
     */
    private Value parseValue() {
        if (index < json.length() && json.charAt(index) == '"') {
            return new Value(parseString(), true);
        }
        int start = index;
        while (index < json.length() && ",}] \t\r\n".indexOf(json.charAt(index)) == -1) {
            index++;
        }
        if (start == index) {
            throw error("Expected a field value");
        }
        String value = json.substring(start, index);
        if (!value.matches("-?(0|[1-9]\\d*)(\\.\\d+)?([eE][+-]?\\d+)?")) {
            throw error("Expected a string or number");
        }
        return new Value(value, false);
    }

    /**
     * Parses a JSON string, decoding its supported escape sequences.
     *
     * @return the decoded string
     * @throws IllegalArgumentException if the string or an escape sequence is malformed
     */
    private String parseString() {
        expect('"');
        StringBuilder value = new StringBuilder();
        while (index < json.length()) {
            char current = json.charAt(index++);
            if (current == '"') {
                return value.toString();
            }
            if (current == '\\') {
                if (index == json.length()) {
                    throw error("Unterminated escape sequence");
                }
                char escaped = json.charAt(index++);
                switch (escaped) {
                    case '"':
                    case '\\':
                    case '/':
                        value.append(escaped);
                        break;
                    case 'b':
                        value.append('\b');
                        break;
                    case 'f':
                        value.append('\f');
                        break;
                    case 'n':
                        value.append('\n');
                        break;
                    case 'r':
                        value.append('\r');
                        break;
                    case 't':
                        value.append('\t');
                        break;
                    case 'u':
                        value.append(parseUnicodeEscape());
                        break;
                    default:
                        throw error("Invalid escape sequence");
                }
            } else if (current < 0x20) {
                throw error("Unescaped control character in string");
            } else {
                value.append(current);
            }
        }
        throw error("Unterminated string");
    }

    /**
     * Parses the four hexadecimal digits following a JSON Unicode escape.
     *
     * @return the decoded character
     * @throws IllegalArgumentException if the escape is incomplete or invalid
     */
    private char parseUnicodeEscape() {
        if (index + 4 > json.length()) {
            throw error("Incomplete Unicode escape");
        }
        try {
            char value = (char) Integer.parseInt(json.substring(index, index + 4), 16);
            index += 4;
            return value;
        } catch (NumberFormatException e) {
            throw error("Invalid Unicode escape");
        }
    }

    /**
     * Returns a required string field, rejecting missing or non-string values.
     *
     * @param fields parsed object fields
     * @param name required field name
     * @return the field value
     * @throws IllegalArgumentException if the field is missing or is not a string
     */
    private static String stringField(Map<String, Value> fields, String name) {
        Value value = required(fields, name);
        if (!value.string()) {
            throw new IllegalArgumentException("Expected string field: " + name);
        }
        return value.text();
    }

    /**
     * Returns a required numeric field as text, rejecting missing or string values.
     *
     * @param fields parsed object fields
     * @param name required field name
     * @return the numeric value as text
     * @throws IllegalArgumentException if the field is missing or is a string
     */
    private static String numberField(Map<String, Value> fields, String name) {
        Value value = required(fields, name);
        return numberValue(value, name);
    }

    /**
     * Returns a string value, rejecting values parsed as JSON numbers.
     *
     * @param value parsed value
     * @param name field name used in the error message
     * @return the string content
     * @throws IllegalArgumentException if the value is not a JSON string
     */
    private static String stringValue(Value value, String name) {
        if (!value.string()) {
            throw new IllegalArgumentException("Expected string field: " + name);
        }
        return value.text();
    }

    /**
     * Returns a numeric value as text, rejecting values parsed as JSON strings.
     *
     * @param value parsed value
     * @param name field name used in the error message
     * @return the numeric content as text
     * @throws IllegalArgumentException if the value is a JSON string
     */
    private static String numberValue(Value value, String name) {
        if (value.string()) {
            throw new IllegalArgumentException("Expected numeric field: " + name);
        }
        return value.text();
    }

    /**
     * Looks up a required field or throws if it is absent.
     *
     * @param fields parsed object fields
     * @param name required field name
     * @return the parsed field value
     * @throws IllegalArgumentException if the field is absent
     */
    private static Value required(Map<String, Value> fields, String name) {
        Value value = fields.get(name);
        if (value == null) {
            throw new IllegalArgumentException("Missing order field: " + name);
        }
        return value;
    }

    /**
     * Advances past JSON whitespace characters from the current position.
     */
    private void skipWhitespace() {
        while (index < json.length() && " \t\r\n".indexOf(json.charAt(index)) >= 0) {
            index++;
        }
    }

    /**
     * Consumes the expected character if present.
     *
     * @param expected character to consume
     * @return {@code true} if the character was present and consumed; otherwise {@code false}
     */
    private boolean consume(char expected) {
        if (index < json.length() && json.charAt(index) == expected) {
            index++;
            return true;
        }
        return false;
    }

    /**
     * Requires and consumes the expected character.
     *
     * @param expected character that must be present
     * @throws IllegalArgumentException if the character does not match
     */
    private void expect(char expected) {
        if (!consume(expected)) {
            throw error("Expected '" + expected + "'");
        }
    }

    /**
     * Creates a parse exception that includes the current input position.
     *
     * @param message description of the parse error
     * @return a position-aware parse exception
     */
    private IllegalArgumentException error(String message) {
        return new IllegalArgumentException(message + " at position " + index);
    }

    private static final class Value {
        private final String text;
        private final boolean string;

        /**
         * Stores a parsed value and whether it originated from a JSON string.
         *
         * @param text textual representation of the value
         * @param string {@code true} if the value originated from a JSON string
         */
        private Value(String text, boolean string) {
            this.text = text;
            this.string = string;
        }

        /**
         * Returns the value's textual content.
         *
         * @return the textual representation
         */
        private String text() {
            return text;
        }

        /**
         * Reports whether the parsed value was a JSON string.
         *
         * @return {@code true} if the value originated from a JSON string
         */
        private boolean string() {
            return string;
        }
    }
}
