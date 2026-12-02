// This is the door for /orders.
//
// POST:
// 1. Read the request's body as text.
// 2. Translate JSON to a Order object with the OrdersJsonParser.
// 3. Call matchingEngine.place(order)
// 4. Write back a ack as JSON.
//
// GET:
// 1. Read data/orders.json, or return an empty list if it does not exist yet.
// 2. Send back the resting orders with status 200.
//
// Example of a call:
// curl -X POST http://localhost:8080/orders \
//  -H "Content-Type: application/json" \
//  -d '{"request_id":"...","account_id":100001,"symbol":"AAPL","side":"buy","price":100,"quantity":10}'
//
// curl http://localhost:8080/orders

package api;

import com.sun.net.httpserver.HttpExchange;
import engine.MatchingEngine;
import engine.domain.MatchResult;
import engine.domain.Order;
import engine.domain.OrderAck;
import engine.domain.OrdersJsonParser;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import serialization.JsonSerializer;

/**
 * Handles requests for the {@code /orders} endpoint.
 *
 * GET returns the resting orders as JSON. POST parses and submits a new order
 * to the shared matching engine, then returns its acknowledgement.
 */
public class Orders
{
    // Same engine instance for every POST, so the order book stays alive
    private final MatchingEngine matchingEngine;

    /**
     * Creates an orders handler backed by the supplied matching engine.
     *
     * @param matchingEngine shared engine used to validate and match submitted orders
     */
    public Orders(MatchingEngine matchingEngine)
    {
        this.matchingEngine = matchingEngine;
    }

    /**
     * Routes an HTTP request to the GET or POST handler.
     *
     * @param request HTTP exchange to handle
     * @throws IOException if reading the request or writing the response fails
     */
    public void handle(HttpExchange request) throws IOException
    {
        String method = request.getRequestMethod();
        if ("GET".equals(method))
        {
            getOrders(request);
            return;
        }
        
        if ("POST".equals(method))
        {
            placeOrder(request);
            return;
        }

        writeResponse(request, 405, "Use GET or POST\n");
    }

    /**
     * Returns the persisted resting orders, or an empty JSON array if none exist.
     *
     * @param request HTTP exchange for the GET request
     * @throws IOException if the order file cannot be read or the response cannot be written
     */
    private void getOrders(HttpExchange request) throws IOException
    {
        // Resting orders are written by MatchingEngine. Before the first order the file may be missing or empty.
        Path ordersFile = Path.of("data", "orders.json");
        if (!Files.exists(ordersFile))
        {
            writeResponse(request, 200, "[]\n");
            return;
        }

        byte[] ordersFileBytes = Files.readAllBytes(ordersFile);
        String ordersJson = new String(ordersFileBytes, StandardCharsets.UTF_8);
        if (ordersJson.isBlank())
        {
            writeResponse(request, 200, "[]\n");
            return;
        }
        
        writeResponse(request, 200, ordersJson);
    }

    /**
     * Parses, validates, and submits an order from the request body.
     *
     * @param request HTTP exchange containing the order JSON
     * @throws IOException if submitting the order or writing the response fails
     */
    private void placeOrder(HttpExchange request) throws IOException
    {
        // Read the raw JSON body from the client
        byte[] requestBytes = request.getRequestBody().readAllBytes();
        String orderJson = new String(requestBytes, StandardCharsets.UTF_8);

        try {
            // Turn JSON into an Order, then let the engine validate and match it
            Order order = OrdersJsonParser.parseNewOrder(orderJson);
            MatchResult result = matchingEngine.place(order); // Do something with the result, e.g., log it or send it back to the client

            if (result.getAck().getStatus() == OrderAck.Status.REJECTED) {
                // Engine rejected the order, for example, bad fields and so on.
                writeResponse(request, 400, JsonSerializer.orderAckToJson(result.getAck()));
                return;
            }

            // Engine accepted the order so send the acknowledgement back
            writeResponse(request, 200, JsonSerializer.orderAckToJson(result.getAck()));

        } catch (IllegalArgumentException | DateTimeException e) {
            // JSON could not be parsed into a valid order
            writeResponse(request, 400, JsonSerializer.errorToJson("Invalid order"));
        }
    }

    /**
     * Writes a response with a JSON content type and the supplied status and body.
     *
     * @param request HTTP exchange receiving the response
     * @param statusCode HTTP status code to send
     * @param responseText response body text
     * @throws IOException if sending the response headers or body fails
     */
    private static void writeResponse(HttpExchange request, int statusCode, String responseText) throws IOException
    {
        byte[] responseBytes = responseText.getBytes(StandardCharsets.UTF_8);

        request.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        request.sendResponseHeaders(statusCode, responseBytes.length);

        try (OutputStream responseBody = request.getResponseBody())
        {
            responseBody.write(responseBytes);
        }
    }
}
