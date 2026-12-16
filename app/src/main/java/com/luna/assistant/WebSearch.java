package com.luna.assistant;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class WebSearch {
    private WebSearch() {}

    public static String search(String query) throws Exception {
        String address = "https://html.duckduckgo.com/html/?q=" +
                URLEncoder.encode(query, "UTF-8");
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36");
        connection.setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9,en;q=0.7");
        try {
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new Exception("Arama servisine ulaşılamadı (HTTP " + status + ").");
            }
            StringBuilder html = new StringBuilder();
            try (InputStream stream = connection.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null && html.length() < 1200000) {
                    html.append(line).append('\n');
                }
            }
            String page = html.toString();
            Pattern resultPattern = Pattern.compile(
                "<a[^>]*class=\"result__a\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>.*?<(?:a|div)[^>]*class=\"result__snippet\"[^>]*>(.*?)</(?:a|div)>",
                Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
            Matcher matcher = resultPattern.matcher(page);
            StringBuilder results = new StringBuilder();
            int count = 0;
            while (matcher.find() && count < 5) {
                String link = clean(matcher.group(1));
                String title = clean(matcher.group(2));
                String snippet = clean(matcher.group(3));
                if (title.isEmpty() || snippet.isEmpty()) continue;
                results.append(++count).append(". ").append(title).append('\n')
                       .append(snippet).append('\n')
                       .append("Kaynak: ").append(link).append("\n\n");
            }
            if (count == 0) {
                throw new Exception("Arama sonucu alınamadı. Biraz sonra tekrar dene.");
            }
            return results.toString();
        } finally {
            connection.disconnect();
        }
    }

    private static String clean(String value) {
        return value.replaceAll("(?is)<script.*?</script>", " ")
                .replaceAll("(?is)<style.*?</style>", " ")
                .replaceAll("<[^>]+>", " ")
                .replace("&amp;", "&").replace("&quot;", "\"")
                .replace("&#x27;", "'").replace("&#39;", "'")
                .replace("&lt;", "<").replace("&gt;", ">")
                .replace("&nbsp;", " ").replaceAll("\\s+", " ")
                .trim();
    }
}
