package client;


import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.function.Supplier;

public class Client {

    private final String password;
    private final String username;
    private HttpClient client;
    // The url of the flopBox proxy
    private String path;
    private HashMap<String, String[]> ftpList;


    public Client(String url,String username,String password){
        this.username = username;
        this.password = password;
        this.path = url+"/" + this.username + "/ftp/";
        setup();

    }

    public void setup(){
        client = HttpClient.newHttpClient();
    }

    public void setFTPList(HashMap<String, String[]> ftpList) {
        this.ftpList = ftpList;
    }
    
    public void copyFTP() throws URISyntaxException, IOException, InterruptedException {
        for(String alias : ftpList.keySet()){
            downloadTree(alias,ftpList.get(alias)[0],ftpList.get(alias)[0]);
        }
    }

    public void downloadTree(String alias,String username,String password) throws URISyntaxException, IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(this.path + alias))
                .header("passwordFB", this.password)
                .header("usernameFTP", username)
                .header("passwordFTP", password)
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        System.out.println(response.statusCode());
        System.out.println(response.body());  
    }
    
    public void uploadFile(String alias, 
    					   Supplier<? extends InputStream> streamSupplier, 
    					   String path) throws URISyntaxException, IOException, InterruptedException {
    	HttpRequest request = HttpRequest.newBuilder()
    			.uri(new URI(this.path + alias + "/upl"))
    			.header("passwordFB", this.password)
                .header("usernameFTP", ftpList.get(alias)[0])
                .header("passwordFTP", ftpList.get(alias)[1])
    			.POST(HttpRequest.BodyPublishers.ofInputStream(streamSupplier))
    			.build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        System.out.println(response.statusCode());
        System.out.println(response.body()); 
    }
    
    public void downloadFile(String alias, 
    					   String path) throws URISyntaxException, IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(this.path + alias + "/" + path))
                .header("passwordFB", this.password)
                .header("usernameFTP", ftpList.get(alias)[0])
                .header("passwordFTP", ftpList.get(alias)[1])
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        System.out.println(response.statusCode());
        System.out.println(response.body()); 
    }
    
    
    public void run() {
    	while (true) {
    		
    	}
    }


}
