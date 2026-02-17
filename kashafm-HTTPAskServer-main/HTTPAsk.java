import java.net.*;
import java.io.*;
import tcpclient.TCPClient;

public class HTTPAsk {
    public static void main(String[] args) throws IOException {
        // Kontrollerar att ett portnummer skickats in som argument
        if (args.length != 1) {
            System.err.println("Usage: java HTTPAsk <port>");
            return;
        }

        int port = Integer.parseInt(args[0]); // Hämtar portnumret

        // Skapar en ServerSocket som lyssnar på den angivna porten
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            while (true) {
                try (Socket clientSocket = serverSocket.accept()) { // Väntar på att en klient ansluter
                    handleRequest(clientSocket); // Hanterar klientens förfrågan
                } catch (IOException e) {
                    System.err.println("Error handling client request: " + e.getMessage());
                }
            }
        }
    }

    private static void handleRequest(Socket clientSocket) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
        OutputStream out = clientSocket.getOutputStream(); // Skapar en OutputStream för att skicka svar

        // Läser den första raden i HTTP-förfrågan
        String requestLine = reader.readLine();
        if (requestLine == null) {
            sendResponse(out, "400 Bad Request", "Invalid Request");
            return;
        }

        // ** Read the rest of the HTTP headers to handle persistent connections correctly **
        String line;
        while ((line = reader.readLine()) != null && !line.isEmpty()) {
            // Loopar igenom och ignorerar headers
        }

        // ** Kontrollera om det är en giltig GET-förfrågan **
        if (!requestLine.startsWith("GET /ask?") || !requestLine.endsWith("HTTP/1.1")) {
            sendResponse(out, "400 Bad Request", "Malformed HTTP Request");
            return;
        }

        // Extraherar parametrarna från URL-strängen
        String[] queryParams = requestLine.split(" ")[1].substring(5).split("&");
        String hostname = null, string = "";
        Integer port = null, timeout = null, limit = null;
        boolean shutdown = false;

        // Loopar igenom parametrarna och tilldelar värden
        for (String param : queryParams) {
            String[] keyValue = param.split("=");
            if (keyValue.length != 2) continue;
            try {
                switch (keyValue[0]) {
                    case "hostname": hostname = keyValue[1]; break; // Värdnamn för servern
                    case "port": port = Integer.parseInt(keyValue[1]); break; // Portnummer för anslutning
                    case "string": string = keyValue[1] + "\n"; break; // Sträng att skicka till servern
                    case "shutdown": shutdown = Boolean.parseBoolean(keyValue[1]); break; // Stäng anslutningen?
                    case "limit": limit = Integer.parseInt(keyValue[1]); break; // Begränsa mottagna bytes
                    case "timeout": timeout = Integer.parseInt(keyValue[1]); break; // Timeout för svar
                }
            } catch (NumberFormatException e) {
                sendResponse(out, "400 Bad Request", "Invalid Parameter Value");
                return;
            }
        }

        // Om hostname eller port saknas, skicka felmeddelande
        if (hostname == null || port == null) {
            sendResponse(out, "400 Bad Request", "Missing Required Parameters");
            return;
        }

        try {
            // Skapar en TCP-klient och skickar en förfrågan
            TCPClient tcpClient = new TCPClient(shutdown, timeout, limit);
            byte[] responseBytes = tcpClient.askServer(hostname, port, string.getBytes());
            sendResponse(out, "200 OK", new String(responseBytes)); // Skickar svaret till klienten
        } catch (IOException e) {
            sendResponse(out, "500 Internal Server Error", "TCP Connection Error"); // Om något går fel, skicka felmeddelande
        }
    }

    private static void sendResponse(OutputStream out, String status, String content) throws IOException {
        // Skapar HTTP-svar med status och innehåll
        String response = "HTTP/1.1 " + status + "\r\n"
                        + "Content-Type: text/plain\r\n"
                        + "Content-Length: " + content.length() + "\r\n\r\n"
                        + content;
        out.write(response.getBytes()); // Skickar svaret till klienten
        out.flush(); // Säkerställer att allt skickas direkt
    }
}
