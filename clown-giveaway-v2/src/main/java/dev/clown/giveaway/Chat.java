package dev.clown.giveaway;

import com.google.gson.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.*;
import java.util.regex.*;

class Chat {
    final ConcurrentLinkedQueue<String[]> queue = new ConcurrentLinkedQueue<>();
    private static final Pattern JOIN = Pattern.compile("(?i)^!join(?:\\s+(\\.?[A-Za-z0-9_ ]{1,16}))?\\s*$");
    private static final Pattern TWITCH = Pattern.compile("^:(\\w+)!\\S+ PRIVMSG #\\w+ :(.*)$");
    private final HttpClient http = HttpClient.newHttpClient();
    private volatile int session;
    private volatile WebSocket socket;

    void close() {
        session++;
        if (socket != null) socket.abort();
        socket = null;
    }

    void connect(Mod.Config c) {
        close();
        int id = session;
        if (!c.twitchChannel.isBlank()) twitch(c.twitchChannel.toLowerCase().trim(), id);
        if (!c.youtubeApiKey.isBlank() && !c.youtubeVideoId.isBlank()) {
            Thread t = new Thread(() -> youtube(c.youtubeApiKey, c.youtubeVideoId, id), "giveaway-youtube");
            t.setDaemon(true);
            t.start();
        }
    }

    private void message(String source, String user, String text) {
        Matcher m = JOIN.matcher(text.trim());
        if (!m.matches()) return;
        String name = m.group(1) != null ? m.group(1).trim() : user.replaceFirst("^@", "");
        if (name.length() > 16) name = name.substring(0, 16);
        if (!name.isEmpty()) queue.add(new String[] {source + ":" + user, name});
    }

    private void twitch(String channel, int id) {
        http.newWebSocketBuilder().buildAsync(URI.create("wss://irc-ws.chat.twitch.tv:443"), new WebSocket.Listener() {
            final StringBuilder buffer = new StringBuilder();
            public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                buffer.append(data);
                if (last) {
                    for (String line : buffer.toString().split("\r\n")) {
                        if (line.startsWith("PING")) ws.sendText("PONG :tmi.twitch.tv", true);
                        Matcher m = TWITCH.matcher(line);
                        if (id == session && m.matches()) message("twitch", m.group(1), m.group(2));
                    }
                    buffer.setLength(0);
                }
                ws.request(1);
                return null;
            }
        }).thenAccept(ws -> {
            if (id != session) { ws.abort(); return; }
            socket = ws;
            ws.sendText("NICK justinfan4964", true).thenCompose(s -> s.sendText("JOIN #" + channel, true));
        }).exceptionally(e -> { e.printStackTrace(); return null; });
    }

    private JsonObject get(String url) throws Exception {
        var res = http.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new IllegalStateException("YouTube error " + res.statusCode());
        return JsonParser.parseString(res.body()).getAsJsonObject();
    }

    private void youtube(String key, String video, int id) {
        String api = "https://www.googleapis.com/youtube/v3/";
        Instant opened = Instant.now();
        try {
            String chatId = get(api + "videos?part=liveStreamingDetails&id=" + video + "&key=" + key)
                .getAsJsonArray("items").get(0).getAsJsonObject()
                .getAsJsonObject("liveStreamingDetails").get("activeLiveChatId").getAsString();
            String page = "";
            while (id == session) {
                JsonObject res = get(api + "liveChat/messages?part=snippet,authorDetails&maxResults=200&liveChatId="
                    + URLEncoder.encode(chatId, StandardCharsets.UTF_8) + "&key=" + key + page);
                for (JsonElement el : res.getAsJsonArray("items")) {
                    JsonObject s = el.getAsJsonObject().getAsJsonObject("snippet");
                    if (id != session || !s.has("displayMessage")
                        || Instant.parse(s.get("publishedAt").getAsString()).isBefore(opened)) continue;
                    message("youtube", el.getAsJsonObject().getAsJsonObject("authorDetails")
                        .get("displayName").getAsString(), s.get("displayMessage").getAsString());
                }
                page = "&pageToken=" + res.get("nextPageToken").getAsString();
                Thread.sleep(Math.max(5000, res.get("pollingIntervalMillis").getAsLong()));
            }
        } catch (Exception e) {
            System.err.println("YouTube chat stopped: " + e.getMessage());
        }
    }
}
