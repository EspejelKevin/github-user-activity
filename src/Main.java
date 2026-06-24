import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class Main {
    public static void main(String[] args) {
        // entrypoint
        String username = validateInput(args);
        System.out.println("Your username is: " + username);

        HttpResponse<String> response = consumeAPI(username);

        String data = validateResponse(response);

        Map<String, List<String>> eventDetails = mappingData(data);

        showUserActivity(eventDetails);
    }

    // validate input (username argument)
    public static String validateInput(String[] args) {
        if (args.length != 1) {
            throw new RuntimeException("invalid input, required one argument <username>");
        }

        String username = args[0];

        Pattern pattern = Pattern.compile("^(?i)[a-z0-9](?:[a-z0-9]|-(?=[a-z0-9])){0,38}$");
        Matcher matcher = pattern.matcher(username);

        if (!matcher.matches()) {
            throw new RuntimeException("invalid input, required a valid username");
        }

        return username;
    }

    // consume API REST: https://api.github.com/users/<username>/events
    public static HttpResponse<String> consumeAPI(String username) {
        HttpResponse<String> response;

        try (HttpClient client = HttpClient.newHttpClient()){

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.github.com/users/" + username + "/events"))
                    .setHeader("Accept", "application/vnd.github+json")
                    .GET()
                    .build();

            response = client.send(request, BodyHandlers.ofString());
        } catch (IOException | InterruptedException e) {
            throw new RuntimeException(e.getMessage());
        }

        return response;
    }

    // validate status code from response received
    public static String validateResponse(HttpResponse<String> response) {
        if (response.statusCode() != 200) {
            throw new RuntimeException("failed response, status code: " + response.statusCode());
        }

        return response.body();
    }

    // mapping date from response
    public static Map<String, List<String>> mappingData(String data) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode rootNode = mapper.readTree(data);

            Map<String, List<String>> eventDetails = new HashMap<>();

            for (JsonNode node: rootNode) {
                String eventType = node.get("type").asText();
                String repoName = node.get("repo").get("name").asText();

                if (!eventDetails.containsKey(eventType)) {
                    List<String> repos = new ArrayList<>();
                    repos.add(repoName);
                    eventDetails.put(eventType, repos);
                } else {
                    List<String> eventRepos = eventDetails.get(eventType);
                    eventRepos.add(repoName);
                }
            }

            return eventDetails;
        } catch (JsonProcessingException e) {
            throw new RuntimeException("error while mapping json data from response");
        }
    }

    // show information about events by user
    public static void showUserActivity(Map<String, List<String>> eventDetails) {
        System.out.println("\nYour github activity:");
        eventDetails.forEach((evenType, repos) -> {
            String inRepos = repos.stream().distinct().collect(Collectors.joining(", "));
            System.out.println(repos.size() + " event(s) of type: '" + evenType + "' in: " + inRepos);
        });
    }
}