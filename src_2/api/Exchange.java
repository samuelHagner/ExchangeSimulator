// 1. Creates an HTTP server on port 8080, or the port given with -Dport=... at start.
// 2. Creates one shared MatchingEngine for all requests.
// 3. Connects three URLs to their handlers:
//      /orders  -> Orders     (POST places an order, GET lists the order book)
//      /trades  -> Trades     (GET returns the trade history)
//      /        -> Dashboard  (serves the web page from web/)
// 4. Starts the server.

package api;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import engine.MatchingEngine;

import java.io.IOException;
import java.net.InetSocketAddress;

public class Exchange
{
    public HttpServer start() throws IOException
    {
        // Create the server and one shared matching engine for all requests
        // Port can be chosen at start: java -Dport=9090 -cp out Main (default 8080)
        int port = Integer.getInteger("port", 8080);
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        MatchingEngine matchingEngine = new MatchingEngine();

        // Handler for placing and reading orders
        Orders ordersHandler = new Orders(matchingEngine);
        HttpHandler ordersHandlerMethod = ordersHandler::handle;

        // Handler for reading trade history
        Trades tradesHandler = new Trades();
        HttpHandler tradesGetHandler = tradesHandler::handleGet;

        server.createContext("/orders", ordersHandlerMethod);
        server.createContext("/trades", tradesGetHandler);
        server.createContext("/", new Dashboard());

        server.start();

        System.out.println("Listening on http://localhost:" + port);
        return server;
    }
}
