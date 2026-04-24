import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

public class QuizLeaderboardSystem {

    private static final String BASE_URL = "https://devapigw.vidalhealthtpa.com/srm-quiz-task";
    private static final String REG_NO = "RA2311003011131"; 

    public static void main(String[] args) {
        try {
            Map<String, Integer> leaderboardMap = new HashMap<>();
            Set<String> processedEvents = new HashSet<>();

            // Poll API 10 times (poll = 0 to 9)
            for (int poll = 0; poll < 10; poll++) {
                System.out.println("Fetching poll: " + poll);
                String response = getApiResponse(poll);

                if (response != null && !response.isEmpty()) {
                    JSONObject json = new JSONObject(response);
                    JSONArray events = json.getJSONArray("events");

                    for (int i = 0; i < events.length(); i++) {
                        JSONObject event = events.getJSONObject(i);

                        String roundId = event.getString("roundId");
                        String participant = event.getString("participant");
                        int score = event.getInt("score");

                        // Deduplication using roundId + participant
                        String uniqueKey = roundId + "_" + participant;

                        if (!processedEvents.contains(uniqueKey)) {
                            processedEvents.add(uniqueKey);
                            leaderboardMap.put(
                                participant,
                                leaderboardMap.getOrDefault(participant, 0) + score
                            );
                        }
                    }
                }

                // Mandatory 5-second delay
                Thread.sleep(5000);
            }

            // Sort leaderboard by totalScore descending
            List<Map.Entry<String, Integer>> leaderboardList =
                    new ArrayList<>(leaderboardMap.entrySet());

            leaderboardList.sort((a, b) -> b.getValue() - a.getValue());

            int totalScore = 0;
            JSONArray leaderboardArray = new JSONArray();

            System.out.println("\nFinal Leaderboard:");
            for (Map.Entry<String, Integer> entry : leaderboardList) {
                JSONObject participantObj = new JSONObject();
                participantObj.put("participant", entry.getKey());
                participantObj.put("totalScore", entry.getValue());

                leaderboardArray.put(participantObj);
                totalScore += entry.getValue();

                System.out.println(entry.getKey() + " -> " + entry.getValue());
            }

            System.out.println("\nTotal Score Across All Users: " + totalScore);

            // Submit once
            submitLeaderboard(leaderboardArray);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static String getApiResponse(int poll) {
        try {
            String urlString = BASE_URL + "/quiz/messages?regNo=" + REG_NO + "&poll=" + poll;
            URL url = new URL(urlString);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();

            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");

            BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream())
            );

            StringBuilder response = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                response.append(line);
            }
            br.close();
            conn.disconnect();

            return response.toString();

        } catch (Exception e) {
            System.out.println("Error fetching poll " + poll + ": " + e.getMessage());
            return null;
        }
    }

    private static void submitLeaderboard(JSONArray leaderboardArray) {
        try {
            URL url = new URL(BASE_URL + "/quiz/submit");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();

            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);

            JSONObject requestBody = new JSONObject();
            requestBody.put("regNo", REG_NO);
            requestBody.put("leaderboard", leaderboardArray);

            OutputStream os = conn.getOutputStream();
            os.write(requestBody.toString().getBytes());
            os.flush();
            os.close();

            BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream())
            );

            StringBuilder response = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                response.append(line);
            }
            br.close();
            conn.disconnect();

            System.out.println("\nSubmission Response:");
            System.out.println(response.toString());

        } catch (Exception e) {
            System.out.println("Submission failed: " + e.getMessage());
        }
    }
}
