import java.nio.file.Files;
import java.nio.file.Paths;
import java.io.OutputStream;
import java.io.IOException;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import java.net.InetSocketAddress;

public class Server {
    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(8000), 0);

        // Serve index.html
        server.createContext("/", new FileHandler("web/index.html"));

        // Serve CSS, JS, Images
        server.createContext("/assets", new FileHandler("web/assets"));

        server.setExecutor(null);
        server.start();
        System.out.println("Server started on http://localhost:8000");
    }

    static class FileHandler implements HttpHandler {
        private String basePath;

        public FileHandler(String basePath) {
            this.basePath = basePath;
        }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String requestedPath = exchange.getRequestURI().getPath();
            String filePath = basePath;

            // If accessing /assets/... keep the path
            if (requestedPath.startsWith("/assets")) {
                filePath += requestedPath.replaceFirst("/assets", "");
            }

            // Default to index.html if root
            if (filePath.equals("web/index.html") || Files.exists(Paths.get(filePath))) {
                byte[] response = Files.readAllBytes(Paths.get(filePath));
                // Set content type based on file extension
                if (filePath.endsWith(".css")) {
                    exchange.getResponseHeaders().set("Content-Type", "text/css");
                } else if (filePath.endsWith(".js")) {
                    exchange.getResponseHeaders().set("Content-Type", "application/javascript");
                } else if (filePath.endsWith(".html")) {
                    exchange.getResponseHeaders().set("Content-Type", "text/html");
                } else if (filePath.matches(".*\\.(png|jpg|jpeg|gif)$")) {
                    exchange.getResponseHeaders().set("Content-Type", "image/png");
                }

                exchange.sendResponseHeaders(200, response.length);
                OutputStream os = exchange.getResponseBody();
                os.write(response);
                os.close();
            } else {
                // File not found
                String notFound = "404 Not Found";
                exchange.sendResponseHeaders(404, notFound.getBytes().length);
                OutputStream os = exchange.getResponseBody();
                os.write(notFound.getBytes());
                os.close();
            }
        }
    }
}
