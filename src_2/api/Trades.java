// The door for GET calls /trades
//
// 1. Check that the method is GET
// 2. Read data/trades.json, or return an empty list if it does not exist yet
// 3. Send back the contents with status 200.
//
// Example:
// curl http://localhost:8080/trades

package api;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import serialization.JsonSerializer;

/**
 * Handles GET requests for the {@code /trades} endpoint.
 *
 * Returns the persisted trade history as JSON, or an empty array when no
 * history has been written yet.
 */
public class Trades
{
    /** Creates a trade-history request handler. */
    public Trades()
    {
    }

    /**
     * Validates the request method and returns the trade history for GET requests.
     *
     * @param request HTTP exchange to handle
     * @throws IOException if the trade file cannot be read or the response cannot be written
     */
    public void handleGet(HttpExchange request) throws IOException
    {
        // Reject anything that is not GET
        boolean isGet = "GET".equals(request.getRequestMethod());
        if (isGet == false)
        {
            writeResponse(request, 405, JsonSerializer.errorToJson("Use GET"));
            return;
        }

        getTrades(request);
    }

    /**
     * Reads and returns the persisted trade history.
     *
     * @param request HTTP exchange receiving the trade-history response
     * @throws IOException if the trade file cannot be read or the response cannot be written
     */
    private void getTrades(HttpExchange request) throws IOException
    {
        // History is written by MatchingEngine. Before the first order the file may be missing or empty.
        Path tradesFile = Path.of("data", "trades.json");
        if (!Files.exists(tradesFile)) {
            writeResponse(request, 200, "[]\n");
            return;
        }

        byte[] tradesFileBytes = Files.readAllBytes(tradesFile);
        String tradesJson = new String(tradesFileBytes, StandardCharsets.UTF_8);
        if (tradesJson.isBlank()) {
            writeResponse(request, 200, "[]\n");
            return;
        }

        writeResponse(request, 200, tradesJson);
    }

    /**
     * Writes a JSON response with the supplied status code and body.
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
