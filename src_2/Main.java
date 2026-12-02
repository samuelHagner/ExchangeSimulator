// Starts the market
// java Main 10 - generates 10 orders and writes orders.json and trades.json
// java Main --simulate [duration-seconds] [interval-millis] - runs an HTTP order event demo


import api.Exchange;
import com.sun.net.httpserver.HttpServer;
import engine.MatchingEngine;
import engine.domain.MatchResult;
import engine.domain.Order;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import simulator.OrderSimulator;

/**
 * Main - the entry point for the exchange simulator.
 *
 * With no arguments, starts the HTTP server. With one numeric argument,
 * generates and places that many orders directly. With {@code --simulate},
 * starts the HTTP server and submits random orders through its API.
 */
public class Main {
    /** Creates the application entry point. */
    public Main() {
    }

    /**
     * Starts the selected simulator mode.
     *
     * @param args command-line arguments selecting the server, batch, or HTTP simulation mode
     * @throws Exception if starting the engine or server, placing orders, or running the simulation fails
     */
    public static void main(String[] args) throws Exception
    {
        // Mode 1 - HTTP demo that posts random orders for a while
        if (args.length > 0 && "--simulate".equals(args[0]))
        {
            runOrderEventDemo(args);
            return;
        }

        // Mode 2 - generate N orders and place them without HTTP
        boolean generateOrders = args.length == 1;
        if (generateOrders)
        {
            int orderCount = Integer.parseInt(args[0]);
            ArrayList<Order> generatedOrders = new OrderSimulator().generateRandomOrders(orderCount);
            MatchingEngine matchingEngine = new MatchingEngine();

            for (Order generatedOrder : generatedOrders)
            {
                MatchResult result = matchingEngine.place(generatedOrder);
                System.out.println(result.getAck().getStatus() + " " + generatedOrder.getOrderId()
                        + " trades=" + result.getTrades().size());
            }
            return;
        }

        // Start the HTTP server for the exchange
        new Exchange().start();
    }

    /**
     * Starts the HTTP server and submits random orders for a configured duration.
     *
     * @param args command-line arguments containing {@code --simulate}, an optional duration in seconds,
     *             and an optional interval in milliseconds
     * @throws IllegalArgumentException if more than three arguments are supplied
     * @throws Exception if the server or order event simulation fails
     */
    private static void runOrderEventDemo(String[] args) throws Exception
    {
        if (args.length > 3)
        {
            throw new IllegalArgumentException("Usage: java Main --simulate [duration-seconds] [interval-millis]");
        }
        long durationSeconds = args.length > 1 ? Long.parseLong(args[1]) : 10;
        long intervalMillis = args.length > 2 ? Long.parseLong(args[2]) : 1000;

        HttpServer server = new Exchange().start();
        try
        {
            Thread sender = new OrderSimulator().sendRandomOrderEvents(
                    URI.create("http://localhost:8080/orders"),
                    Duration.ofSeconds(durationSeconds),
                    Duration.ofMillis(intervalMillis));
            sender.join();
            System.out.println("Random order event demo completed.");
        }
        finally
        {
            server.stop(0);
        }
    }
}
