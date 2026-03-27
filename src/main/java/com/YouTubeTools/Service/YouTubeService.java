package com.YouTubeTools.Service;

import com.YouTubeTools.Model.SearchVideo;
import com.YouTubeTools.Model.Video;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;

@Service
public class YouTubeService {

    @Value("${youtube.api.key}")
    private String apiKey;

    private final RestTemplate restTemplate = new RestTemplate();

    public SearchVideo searchVideos(String videoTitle) {
        // 1. Search for videos using the keyword
        String searchUrl = UriComponentsBuilder.fromHttpUrl("https://www.googleapis.com/youtube/v3/search")
                .queryParam("part", "snippet")
                .queryParam("q", videoTitle)
                .queryParam("type", "video")
                .queryParam("maxResults", 6)
                .queryParam("key", apiKey)
                .toUriString();

        JsonNode searchResponse = restTemplate.getForObject(searchUrl, JsonNode.class);

        if (searchResponse == null || !searchResponse.has("items") || searchResponse.get("items").isEmpty()) {
            throw new RuntimeException("No videos found.");
        }

        List<String> videoIds = new ArrayList<>();
        for (JsonNode item : searchResponse.get("items")) {
            videoIds.add(item.get("id").get("videoId").asText());
        }

        String idsParam = String.join(",", videoIds);

        // 2. Get video details (including tags) for the extracted video IDs
        String videosUrl = UriComponentsBuilder.fromHttpUrl("https://www.googleapis.com/youtube/v3/videos")
                .queryParam("part", "snippet")
                .queryParam("id", idsParam)
                .queryParam("key", apiKey)
                .toUriString();

        JsonNode videosResponse = restTemplate.getForObject(videosUrl, JsonNode.class);

        if (videosResponse == null || !videosResponse.has("items") || videosResponse.get("items").isEmpty()) {
            throw new RuntimeException("Failed to fetch video details.");
        }

        List<Video> videos = new ArrayList<>();
        for (JsonNode item : videosResponse.get("items")) {
            String id = item.get("id").asText();
            JsonNode snippet = item.get("snippet");
            String title = snippet.get("title").asText();
            String channelTitle = snippet.get("channelTitle").asText();
            
            List<String> tags = new ArrayList<>();
            if (snippet.has("tags")) {
                for (JsonNode tag : snippet.get("tags")) {
                    tags.add(tag.asText());
                }
            }

            videos.add(Video.builder()
                    .id(id)
                    .title(title)
                    .channelTitle(channelTitle)
                    .tags(tags)
                    .build());
        }

        if (videos.isEmpty()) {
            throw new RuntimeException("No video details found.");
        }

        Video primaryVideo = videos.get(0);
        List<Video> relatedVideos = videos.subList(1, videos.size());

        return SearchVideo.builder()
                .primaryVideo(primaryVideo)
                .relatedVideos(relatedVideos)
                .build();
    }
}
