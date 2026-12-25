package com.wdbj.notes;

import org.json.JSONArray;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.List;

public class LanServer {
    private ServerSocket serverSocket;
    private volatile boolean running = false;
    private final NoteDbHelper db;

    public LanServer(NoteDbHelper db) {
        this.db = db;
    }

    public int start() throws Exception {
        serverSocket = new ServerSocket(0);
        running = true;
        int port = serverSocket.getLocalPort();
        new Thread(() -> {
            while (running) {
                try {
                    Socket client = serverSocket.accept();
                    handleClient(client);
                } catch (Exception ignored) {
                }
            }
        }).start();
        return port;
    }

    public void stop() {
        running = false;
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (Exception ignored) {
        }
    }

    private void handleClient(Socket client) {
        try (Socket s = client;
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = s.getOutputStream()) {
            String line = in.readLine();
            if (line == null) return;
            String path = "/";
            String[] parts = line.split(" ");
            if (parts.length >= 2) path = parts[1];

            List<NoteDbHelper.Note> notes = db.getAllNotes("");
            byte[] body;
            String contentType;

            if (path.startsWith("/api/notes")) {
                JSONArray arr = new JSONArray();
                for (NoteDbHelper.Note n : notes) {
                    arr.put(n.content);
                }
                body = arr.toString().getBytes(StandardCharsets.UTF_8);
                contentType = "application/json; charset=utf-8";
            } else {
                StringBuilder html = new StringBuilder();
                html.append("<!DOCTYPE html><html><head><meta charset='utf-8'>")
                        .append("<meta name='viewport' content='width=device-width,initial-scale=1'>")
                        .append("<title>wdbj 常用语</title>")
                        .append("<style>body{background:#121212;color:#e0e0e0;font-family:sans-serif;padding:16px;max-width:600px;margin:auto;}")
                        .append(".card{background:#1e1e1e;padding:14px;border-radius:10px;margin-bottom:10px;display:flex;justify-content:space-between;align-items:center;gap:12px;}")
                        .append(".txt{white-space:pre-wrap;word-break:break-word;flex:1;}")
                        .append("button{background:#bb86fc;color:#000;border:none;padding:8px 14px;border-radius:8px;font-weight:bold;cursor:pointer;}")
                        .append("</style></head><body><h2>wdbj 常用语</h2>");
                for (int i = 0; i < notes.size(); i++) {
                    String esc = notes.get(i).content
                            .replace("&", "&amp;")
                            .replace("<", "&lt;")
                            .replace(">", "&gt;");
                    html.append("<div class='card'><div class='txt' id='t").append(i).append("'>")
                            .append(esc)
                            .append("</div><button onclick=\"navigator.clipboard.writeText(document.getElementById('t")
                            .append(i).append("').innerText);this.innerText='已复制';setTimeout(()=>this.innerText='复制',1200)\">复制</button></div>");
                }
                html.append("</body></html>");
                body = html.toString().getBytes(StandardCharsets.UTF_8);
                contentType = "text/html; charset=utf-8";
            }

            String header = "HTTP/1.1 200 OK\r\nContent-Type: " + contentType
                    + "\r\nContent-Length: " + body.length
                    + "\r\nConnection: close\r\n\r\n";
            out.write(header.getBytes(StandardCharsets.US_ASCII));
            out.write(body);
            out.flush();
        } catch (Exception ignored) {
        }
    }

    public static String getLanIp() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces.hasMoreElements()) {
                NetworkInterface iface = ifaces.nextElement();
                if (!iface.isUp() || iface.isLoopback()) continue;
                Enumeration<InetAddress> addrs = iface.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "127.0.0.1";
    }
}
