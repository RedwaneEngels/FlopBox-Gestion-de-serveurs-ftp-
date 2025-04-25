package client;


import javafx.util.Pair;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;

public class Client {

    private final String password;
    private final String username;
    private HttpClient client;
    // the url of the flopBox proxy
    private String url;
    private HashMap<String, Pair<String,String>> ftpList;


    public Client(String url,String username,String password){
        this.url = url;
        this.username = username;
        this.password = password;
        setup();

    }

    public void setup(){
        client = HttpClient.newHttpClient();
    }

    public void setFTPList(HashMap<String, Pair<String,String>> ftpList) {
        this.ftpList = ftpList;
    }
    public void copyFTP() throws URISyntaxException, IOException, InterruptedException {
        for(String alias : ftpList.keySet()){
            downloadTree(alias,ftpList.get(alias).getKey(),ftpList.get(alias).getValue());
        }
    }

    public void downloadTree(String alias,String username,String password) throws URISyntaxException, IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(url+"/"))
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

    }


}
