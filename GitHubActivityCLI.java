import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class GitHubActivityCLI {

    public static void main(String[] args) {
        // 1. Validate Input
        if (args.length < 1) {
            System.out.println("Usage: java GitHubActivityCLI <username>");
            return;
        }

        String username = args[0];
        String apiUrl = "https://api.github.com/users/" + username + "/events";

        try {
            // 2. Setup Connection
            URL url = new URL(apiUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();

            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            // CRITICAL: GitHub API requires a User-Agent header
            conn.setRequestProperty("User-Agent", "Java-GitHub-Activity-CLI");

            int statusCode = conn.getResponseCode();

            // 3. Handle Response Codes
            if (statusCode == 404) {
                System.out.println("Error: User '" + username + "' not found.");
                return;
            }

            if (statusCode != 200) {
                System.out.println("Error: Failed to fetch data. HTTP Status: " + statusCode);
                return;
            }

            // 4. Read the Response
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream())
            );

            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            reader.close();

            // 5. Parse and Output
            parseAndDisplay(username, response.toString());

        } catch (Exception e) {
            System.out.println("Unexpected Error: " + e.getMessage());
        }
    }

    private static void parseAndDisplay(String username, String json) {
        if (json.equals("[]")) {
            System.out.println("No recent activity found for " + username);
            return;
        }

        System.out.println("\nRecent Activity for " + username + ":\n");

        // Split by event start. Each element (except index 0) starts with the event type.
        String[] events = json.split("\"type\":\"");

        // Limit to top 10 activities
        int limit = Math.min(events.length, 11);

        for (int i = 1; i < limit; i++) {
            String eventData = events[i];

            // Extract core fields
            String type = eventData.substring(0, eventData.indexOf("\""));
            String repo = extractValue(eventData, "\"name\":\"", "\"");

            if (repo == null) continue;

            String output;
            switch (type) {
                case "PushEvent":
                    int commits = countOccurrences(eventData, "\"sha\"");
                    output = "Pushed " + commits + " commit(s) to " + repo;
                    break;
                case "IssuesEvent":
                    String action = extractValue(eventData, "\"action\":\"", "\"");
                    output = capitalize(action) + " an issue in " + repo;
                    break;
                case "WatchEvent":
                    output = "Starred " + repo;
                    break;
                case "CreateEvent":
                    String refType = extractValue(eventData, "\"ref_type\":\"", "\"");
                    output = "Created " + refType + " in " + repo;
                    break;
                case "ForkEvent":
                    output = "Forked " + repo;
                    break;
                default:
                    // Clean up name (e.g., PullRequestEvent -> PullRequest)
                    output = type.replace("Event", "") + " activity in " + repo;
                    break;
            }
            System.out.println("- " + output);
        }
    }

    /**
     * Helper to grab a string between two delimiters
     */
    private static String extractValue(String text, String start, String end) {
        int i = text.indexOf(start);
        if (i == -1) return null;
        int j = text.indexOf(end, i + start.length());
        if (j == -1) return null;
        return text.substring(i + start.length(), j);
    }

    /**
     * Counts occurrences of a substring (used for counting commits via SHA keys)
     */
    private static int countOccurrences(String text, String keyword) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(keyword, index)) != -1) {
            count++;
            index += keyword.length();
        }
        return count;
    }

    private static String capitalize(String str) {
        if (str == null || str.isEmpty()) return "Opened";
        return str.substring(0, 1).toUpperCase() + str.substring(1);
    }
}