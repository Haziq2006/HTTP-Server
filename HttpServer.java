import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.HashMap;
import java.util.Map;

public class HttpServer {
    private static final int PORT = 8000;
    private static final int THREAD_POOL_SIZE = 10;
    public static final String WWW_ROOT_STRING = "./www";
    
    public static void main(String[] args) throws IOException {
        ServerSocket serverSocket = new ServerSocket(PORT);
        ExecutorService threadPool = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
        
        System.out.println("HTTP Server running on http://localhost:" + PORT);
        System.out.println("Thread pool size: " + THREAD_POOL_SIZE);
        
        while (true) {
            Socket clientSocket = serverSocket.accept();
            threadPool.submit(new ClientHandler(clientSocket));
        }
    }
}

class ClientHandler implements Runnable {
    private Socket clientSocket;
    private BufferedReader reader;
    private OutputStream outputStream;
    
    public ClientHandler(Socket socket) {
        this.clientSocket = socket;
    }
    

    public void run() {
        try {
            reader = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
            outputStream = clientSocket.getOutputStream();
            
            String requestLine = reader.readLine();
            if (requestLine == null) return;
            
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) return;
            
            String method = parts[0];
            String path = parts[1];
            
            Map<String, String> headers = new HashMap<>();
            String line;
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                String[] headerParts = line.split(": ", 2);
                if (headerParts.length == 2) {
                    headers.put(headerParts[0], headerParts[1]);
                }
            }
            
        
            String body = null;
            if (headers.containsKey("Content-Length")) {
                int contentLength = Integer.parseInt(headers.get("Content-Length"));
                char[] bodyChars = new char[contentLength];
                reader.read(bodyChars, 0, contentLength);
                body = new String(bodyChars);
            }
            
        
            System.out.println(clientSocket.getInetAddress() + " - " + method + " " + path);
            
            handleRequest(method, path, body, headers);
            
        } catch (IOException e) {
            System.err.println("Error handling client: " + e.getMessage());
        } finally {
            try {
                clientSocket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
    
    private void handleRequest(String method, String path, String body, Map<String, String> headers) throws IOException {
        // Default to index.html for root
        if (path.equals("/")) {
            path = "/index.html";
        }
        
        switch (method) {
            case "GET":
                serveFile(path);
                break;
            case "POST":
                handlePost(body);
                break;
            case "DELETE":
                sendResponse(200, "OK", "application/json", "{\"message\": \"DELETE request received\"}");
                break;
            case "PUT":
                sendResponse(200, "OK", "application/json", "{\"message\": \"PUT request received\"}");
                break;
            default:
                sendResponse(405, "Method Not Allowed", "text/plain", "Method not allowed");
                break;
        }
    }
    
    private void serveFile(String path) throws IOException {
        String filePath = HttpServer.WWW_ROOT_STRING + path;
        System.out.println("Looking for file: " + filePath);
System.out.println("Absolute path: " + new File(filePath).getAbsolutePath());
        Path pathObj = Paths.get(filePath);
        

        if (path.contains("..")) {
            sendResponse(403, "Forbidden", "text/html", "<h1>403 Forbidden</h1>");
            return;
        }
        
        File file = new File(filePath);
        if (!file.exists() || !file.isFile()) {
            send404();
            return;
        }
        
    
        String contentType = getContentType(path);
        
    
        byte[] fileContent = Files.readAllBytes(pathObj);
        

        String headers = String.format(
            "HTTP/1.1 200 OK\r\n" +
            "Content-Type: %s\r\n" +
            "Content-Length: %d\r\n" +
            "Connection: close\r\n" +
            "\r\n",
            contentType, fileContent.length
        );
        
        outputStream.write(headers.getBytes());
        outputStream.write(fileContent);
        outputStream.flush();
    }
    
    private void handlePost(String body) throws IOException {
        String responseBody;
        if (body != null) {
            responseBody = "{\"method\": \"POST\", \"received\": \"" + body + "\"}";
        } else {
            responseBody = "{\"method\": \"POST\", \"message\": \"No body received\"}";
        }
        sendResponse(200, "OK", "application/json", responseBody);
    }
    
    private void sendResponse(int statusCode, String statusText, String contentType, String body) throws IOException {
        String response = String.format(
            "HTTP/1.1 %d %s\r\n" +
            "Content-Type: %s\r\n" +
            "Content-Length: %d\r\n" +
            "Connection: close\r\n" +
            "\r\n" +
            "%s",
            statusCode, statusText,
            contentType,
            body.length(),
            body
        );
        outputStream.write(response.getBytes());
        outputStream.flush();
    }
    
    private void send404() throws IOException {
        String body = "<html><body><h1>404 Not Found</h1><p>The requested resource was not found.</p></body></html>";
        sendResponse(404, "Not Found", "text/html", body);
    }
    
    private String getContentType(String path) {
        if (path.endsWith(".html")) return "text/html";
        if (path.endsWith(".css")) return "text/css";
        if (path.endsWith(".js")) return "application/javascript";
        if (path.endsWith(".json")) return "application/json";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
        if (path.endsWith(".png")) return "image/png";
        return "text/plain";
    }
}