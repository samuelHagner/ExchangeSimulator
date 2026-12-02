package serialization;

import engine.domain.Order;
import engine.domain.OrderAck;
import engine.domain.Trade;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Converts order, acknowledgement, and trade objects to JSON strings for HTTP
 * responses and persistence.
 */
public final class JsonSerializer {
    /** Prevents instantiation of this utility class. */
    private JsonSerializer() {
    }

    /**
     * Serializes one order as a JSON object.
     *
     * @param order order to serialize
     * @return the order as a JSON object string
     */
    public static String orderToJson(Order order) {
        return "{"
                + "\"order_id\":\"" + order.getOrderId() + "\","
                + "\"account_id\":" + order.getAccountId() + ","
                + "\"symbol\":" + quote(order.getSymbol()) + ","
                + "\"side\":\"" + order.getSide().name().toLowerCase(Locale.ROOT) + "\","
                + "\"price\":" + order.getPrice() + ","
                + "\"quantity\":" + order.getQuantity() + ","
                + "\"remaining_quantity\":" + order.getRemainingQuantity() + ","
                + "\"timestamp\":" + quote(order.getTimestamp().toString())
                + "}";
    }

    /**
     * Serializes orders as a JSON array.
     *
     * @param orders orders to serialize
     * @return the orders as a JSON array string
     */
    public static String ordersToJson(List<Order> orders) {
        StringBuilder json = new StringBuilder("[\n");
        for (int index = 0; index < orders.size(); index++) {
            Order order = orders.get(index);
            json.append("  {\n");
            json.append("    \"order_id\": \"").append(order.getOrderId()).append("\",\n");
            json.append("    \"account_id\": ").append(order.getAccountId()).append(",\n");
            json.append("    \"symbol\": ").append(quote(order.getSymbol())).append(",\n");
            json.append("    \"side\": \"").append(order.getSide().name().toLowerCase(Locale.ROOT)).append("\",\n");
            json.append("    \"price\": ").append(order.getPrice()).append(",\n");
            json.append("    \"quantity\": ").append(order.getQuantity()).append(",\n");
            json.append("    \"remaining_quantity\": ").append(order.getRemainingQuantity()).append(",\n");
            json.append("    \"timestamp\": ").append(quote(order.getTimestamp().toString())).append('\n');
            json.append("  }");
            if (index < orders.size() - 1) {
                json.append(',');
            }
            json.append('\n');
        }
        return json.append("]\n").toString();
    }

    /**
     * Serializes trades as a JSON array.
     *
     * @param trades trades to serialize
     * @return the trades as a JSON array string
     */
    public static String tradesToJson(List<Trade> trades) {
        StringBuilder json = new StringBuilder("[\n");
        for (int index = 0; index < trades.size(); index++) {
            Trade trade = trades.get(index);
            json.append("  {\n");
            json.append("    \"trade_id\": \"").append(trade.getTradeId()).append("\",\n");
            json.append("    \"symbol\": ").append(quote(trade.getSymbol())).append(",\n");
            json.append("    \"price\": ").append(trade.getPrice()).append(",\n");
            json.append("    \"quantity\": ").append(trade.getQuantity()).append(",\n");
            json.append("    \"buy_order_id\": \"").append(trade.getBuyOrderId()).append("\",\n");
            json.append("    \"buy_account_id\": ").append(trade.getBuyAccountId()).append(",\n");
            json.append("    \"sell_order_id\": \"").append(trade.getSellOrderId()).append("\",\n");
            json.append("    \"sell_account_id\": ").append(trade.getSellAccountId()).append(",\n");
            json.append("    \"timestamp\": ").append(quote(trade.getTimestamp().toString())).append(",\n");
            json.append("    \"remaining_quantity\": ").append(trade.getRemainingQuantity()).append('\n');
            json.append("  }");
            if (index < trades.size() - 1) {
                json.append(',');
            }
            json.append('\n');
        }
        return json.append("]\n").toString();
    }

    /**
     * Serializes an order as a request body for the order API.
     *
     * @param requestId identifier for this order request
     * @param order order whose details are sent in the request
     * @return the request as a JSON object string
     */
    public static String orderRequestToJson(UUID requestId, Order order) {
        return "{"
                + "\"request_id\":\"" + requestId + "\","
                + "\"account_id\":" + order.getAccountId() + ","
                + "\"symbol\":" + quote(order.getSymbol()) + ","
                + "\"side\":\"" + order.getSide().name().toLowerCase(Locale.ROOT) + "\","
                + "\"price\":" + order.getPrice() + ","
                + "\"quantity\":" + order.getQuantity()
                + "}";
    }

    /**
     * Serializes an order acknowledgement as a JSON object.
     *
     * @param ack acknowledgement to serialize
     * @return the acknowledgement as a JSON object string
     */
    public static String orderAckToJson(OrderAck ack) {
        return "{\n"
                + "  \"request_id\": " + (ack.getRequestId() == null ? "null" : "\"" + ack.getRequestId() + "\"") + ",\n"
                + "  \"order_id\": \"" + ack.getOrderId() + "\",\n"
                + "  \"account_id\": " + ack.getAccountId() + ",\n"
                + "  \"status\": \"" + ack.getStatus().name().toLowerCase(Locale.ROOT) + "\",\n"
                + "  \"reject_reason\": " + (ack.getRejectReason() == null ? "null" : quote(ack.getRejectReason())) + ",\n"
                + "  \"timestamp\": " + quote(ack.getTimestamp().toString()) + "\n"
                + "}\n";
    }

    /**
     * Serializes an error message as a JSON object.
     *
     * @param message error message to serialize
     * @return a JSON object containing the error message
     */
    public static String errorToJson(String message) {
        return "{\"error\":" + quote(message) + "}";
    }

    /**
     * Escapes a string and surrounds it with JSON quotation marks.
     *
     * @param value string to quote
     * @return the escaped string in JSON string-literal form
     */
    private static String quote(String value) {
        StringBuilder json = new StringBuilder(value.length() + 2).append('"');
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"':
                    json.append("\\\"");
                    break;
                case '\\':
                    json.append("\\\\");
                    break;
                case '\b':
                    json.append("\\b");
                    break;
                case '\f':
                    json.append("\\f");
                    break;
                case '\n':
                    json.append("\\n");
                    break;
                case '\r':
                    json.append("\\r");
                    break;
                case '\t':
                    json.append("\\t");
                    break;
                default:
                    if (character < 0x20) {
                        json.append(String.format("\\u%04x", (int) character));
                    } else {
                        json.append(character);
                    }
            }
        }
        return json.append('"').toString();
    }
}
