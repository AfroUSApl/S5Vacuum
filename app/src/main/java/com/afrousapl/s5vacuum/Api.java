package com.afrousapl.s5vacuum;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Small HTTP client for Valetudo's local REST API. No Android classes, so it can be tested on a PC. */
final class Api {
    static final class Result {
        final int code; final String body;
        Result(int code, String body) { this.code = code; this.body = body; }
    }

    private Api() {}

    /** Accepts "192.168.1.3", "http://192.168.1.3/#/" and so on; returns "http://host[:port]" or null. */
    static String cleanAddress(String in) {
        String s = in == null ? "" : in.trim();
        if (s.isEmpty()) return null;
        if (!s.contains("://")) s = "http://" + s;
        try {
            URL u = new URL(s);
            String p = u.getProtocol();
            if (!(p.equals("http") || p.equals("https"))) return null;
            if (!u.getHost().matches("[A-Za-z0-9._-]+")) return null;
            return p + "://" + u.getHost() + (u.getPort() > 0 ? ":" + u.getPort() : "");
        } catch (Exception e) { return null; }
    }

    /** Java's own one only exists since Android 8. */
    static String base64(byte[] b) {
        String abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < b.length; i += 3) {
            int n = (b[i] & 255) << 16 | (i + 1 < b.length ? (b[i + 1] & 255) << 8 : 0) | (i + 2 < b.length ? b[i + 2] & 255 : 0);
            s.append(abc.charAt(n >> 18)).append(abc.charAt(n >> 12 & 63)).append(i + 1 < b.length ? abc.charAt(n >> 6 & 63) : '=').append(i + 2 < b.length ? abc.charAt(n & 63) : '=');
        }
        return s.toString();
    }

    static boolean allowed(String method, String path) {
        // Schedules, which the vacuum keeps itself. New ones are POSTed to the list, the others have an id.
        if (path.equals("/api/v2/timers")) return method.equals("GET") || method.equals("POST");
        if (path.matches("/api/v2/timers/[0-9a-fA-F-]{1,64}")) return method.equals("PUT") || method.equals("DELETE");
        return (method.equals("GET") || method.equals("PUT"))
                && path.matches("/api/v2/robot(/[A-Za-z0-9_]+)*")
                || method.equals("GET") && path.equals("/api/v2/valetudo/version")
                || path.equals("/api/v2/valetudo/config/customizations") && (method.equals("GET") || method.equals("PUT"))   // the robot's name
                || method.equals("GET") && path.equals("/api/v2/updater/state")
                || method.equals("PUT") && path.equals("/api/v2/updater");
    }

    /** code 0 means the robot could not be reached. */
    static Result call(String base, String user, String pass, String method, String path, String body) {
        if (base == null || !allowed(method, path)) return new Result(-1, "Request not allowed");
        // This app may only ask Valetudo to look for an update, never to download or install one.
        if (path.equals("/api/v2/updater") && !"{\"action\":\"check\"}".equals(body)) return new Result(-1, "Request not allowed");
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(base + path).openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(4000);
            c.setReadTimeout(8000);
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            if (user != null && !user.isEmpty()) {
                String t = user + ":" + (pass == null ? "" : pass);
                c.setRequestProperty("Authorization", "Basic "
                        + base64(t.getBytes(StandardCharsets.UTF_8)));
            }
            if (method.equals("PUT") || method.equals("POST")) {
                byte[] b = (body == null ? "{}" : body).getBytes(StandardCharsets.UTF_8);
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                c.setFixedLengthStreamingMode(b.length);
                c.getOutputStream().write(b);
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                in.close();
            }
            if (code == 200 && method.equals("PUT")) Watcher.told(path, body);
            return new Result(code, new String(out.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return new Result(0, String.valueOf(e.getMessage()));
        } finally { if (c != null) c.disconnect(); }
    }
}
