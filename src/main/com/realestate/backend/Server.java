import java.nio.file.Files;
import java.nio.file.Paths;
import java.io.OutputStream;
import java.io.IOException;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.ResultSet;

public class Server {

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(8000), 0);
        server.createContext("/", new DynamicFileHandler("../web"));
        server.setExecutor(null);
        server.start();
        System.out.println("Server started on http://localhost:8000");
    }

    // Helper method to get database connection
    private static Connection getDatabaseConnection() throws SQLException {
        String url = "jdbc:mysql://localhost:3306/real_state_db?useSSL=false&serverTimezone=UTC";
        String user = "root";
        String password = ""; // XAMPP default password is empty
        return DriverManager.getConnection(url, user, password);
    }

    static class DynamicFileHandler implements HttpHandler {
        private String baseDir;

        public DynamicFileHandler(String baseDir) {
            this.baseDir = baseDir;
        }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();

            if (path.equals("/")) {
                path = "/index.html";
            }

            String filePath = baseDir + path;

            if (!Files.exists(Paths.get(filePath))) {
                filePath = baseDir + "/page-404.html";
                if (!Files.exists(Paths.get(filePath))) {
                    String notFound = "404 Not Found";
                    exchange.sendResponseHeaders(404, notFound.getBytes().length);
                    OutputStream os = exchange.getResponseBody();
                    os.write(notFound.getBytes());
                    os.close();
                    return;
                }
                exchange.sendResponseHeaders(404, 0);
            } else {
                exchange.sendResponseHeaders(200, 0);
            }

            byte[] response;

            if (filePath.endsWith(".html")) {
                String html = Files.readString(Paths.get(filePath), StandardCharsets.UTF_8);

                // Inject footer
                if (html.contains("<!--footer-->")) {
                    String footer = Files.readString(Paths.get(baseDir + "/components/footer.html"), StandardCharsets.UTF_8);
                    html = html.replace("<!--footer-->", footer);
                }

                // Inject header
                if (html.contains("<!--header-->")) {
                    String header = Files.readString(Paths.get(baseDir + "/components/header.html"), StandardCharsets.UTF_8);
                    html = html.replace("<!--header-->", header);
                }

                // Inject database data (example for houses table)
                if (html.contains("<!--houses-->")) {
                    StringBuilder houseList = new StringBuilder();
                    try (Connection conn = getDatabaseConnection();
                         Statement stmt = conn.createStatement();
                         ResultSet rs = stmt.executeQuery("SELECT * FROM houses")) {

                        while (rs.next()) {
                            houseList.append("<li>")
                                    .append(rs.getString("name"))
                                    .append(" - $")
                                    .append(rs.getDouble("price"))
                                    .append("</li>");
                        }

                    } catch (Exception e) {
                        e.printStackTrace();
                        houseList.append("<li>Error loading houses</li>");
                    }
                    html = html.replace("<!--houses-->", houseList.toString());
                }

                response = html.getBytes(StandardCharsets.UTF_8);

            } else {
                // For CSS, JS, images => send raw bytes
                response = Files.readAllBytes(Paths.get(filePath));
            }

            // Set Content-Type
            if (filePath.endsWith(".css")) {
                exchange.getResponseHeaders().set("Content-Type", "text/css");
            } else if (filePath.endsWith(".js")) {
                exchange.getResponseHeaders().set("Content-Type", "application/javascript");
            } else if (filePath.endsWith(".html")) {
                exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            } else if (filePath.matches(".*\\.(png|jpg|jpeg|gif|svg)$")) {
                String ext = filePath.substring(filePath.lastIndexOf('.') + 1).toLowerCase();
                exchange.getResponseHeaders().set("Content-Type", "image/" + (ext.equals("jpg") ? "jpeg" : ext));
            }

            OutputStream os = exchange.getResponseBody();
            os.write(response);
            os.close();
        }
    }
}
