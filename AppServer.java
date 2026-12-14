import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Paths;

public class AppServer {

    private static final int PORT = 8080;

    public static void start(StudentManager studentManager, CompanyManager companyManager, InterviewScheduler scheduler) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

            server.createContext("/api/", new ApiRouter(studentManager, companyManager, scheduler));

            server.createContext("/", new HttpHandler() {
                @Override
                public void handle(HttpExchange exchange) throws IOException {
                    String path = exchange.getRequestURI().getPath();
                    if (path.equals("/") || path.equals("/index.html")) {
                        path = "/dashboard.html";
                    }

                    java.io.File file = new java.io.File("." + path);
                    if (file.exists() && !file.isDirectory()) {
                        String contentType = getContentType(path);
                        exchange.getResponseHeaders().add("Content-Type", contentType);
                        byte[] bytes = Files.readAllBytes(file.toPath());
                        exchange.sendResponseHeaders(200, bytes.length);
                        try (OutputStream os = exchange.getResponseBody()) {
                            os.write(bytes);
                        }
                    } else {
                        byte[] msg = "404 Not Found".getBytes();
                        exchange.sendResponseHeaders(404, msg.length);
                        try (OutputStream os = exchange.getResponseBody()) {
                            os.write(msg);
                        }
                    }
                }
            });

            server.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(4));
            server.start();

            System.out.println("==========================================");
            System.out.println("  PlacementHub server started!");
            System.out.println("  Open: http://localhost:" + PORT);
            System.out.println("  Press Ctrl+C to stop.");
            System.out.println("==========================================");

        } catch (IOException e) {
            System.out.println("Failed to start server: " + e.getMessage());
        }
    }

    private static String getContentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=UTF-8";
        if (path.endsWith(".css"))  return "text/css";
        if (path.endsWith(".js"))   return "application/javascript";
        if (path.endsWith(".json")) return "application/json";
        if (path.endsWith(".png"))  return "image/png";
        if (path.endsWith(".ico"))  return "image/x-icon";
        return "text/plain";
    }
}
