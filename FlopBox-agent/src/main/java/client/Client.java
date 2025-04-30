package client;


import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
            downloadServerContent(alias,ftpList.get(alias)[0],ftpList.get(alias)[1]);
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

    public List<Map<String, Object>> getContentMainDirectory(String alias, String username, String password)throws URISyntaxException, IOException, InterruptedException{
        HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(this.path + alias + "/content"))
                .header("passwordFB", this.password)
                .header("usernameFTP", username)
                .header("passwordFTP", password)
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        ObjectMapper objectMapper = new ObjectMapper();
        List<Map<String, Object>> fileList = objectMapper.readValue(response.body(),
                objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
        return fileList;
    }

    public void downloadServerContent(String alias, String username,String password) throws URISyntaxException, IOException, InterruptedException {
        List<Map<String, Object>> files = getContentMainDirectory(alias,username,password);

        for(Map<String,Object> file : files){
            downloadFile(alias, (String) file.get("name"));
        }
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
                .uri(new URI(this.path + alias + "/dl/" + path))
                .header("passwordFB", this.password)
                .header("usernameFTP", ftpList.get(alias)[0])
                .header("passwordFTP", ftpList.get(alias)[1])
                .GET()
                .build();
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() == 200) {
            String contentDisposition = response.headers().firstValue("Content-Disposition").orElse("");
            String filename = null;
            if (contentDisposition.contains("filename=")) {
                filename = contentDisposition.split("filename=\"")[1].split("\"")[0];
            }
            if (filename == null) {
                filename = path.substring(path.lastIndexOf("/") + 1);
            }

            Path filePath = Paths.get(filename);
            try (InputStream inputStream = response.body();
                 FileOutputStream fileOutputStream = new FileOutputStream(filePath.toFile())) {
                byte[] buffer = new byte[4096];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    fileOutputStream.write(buffer, 0, bytesRead);
                }
            }

            System.out.println("File downloaded successfully: " + filename);
        } else {
            System.out.println("Failed to download file. Status code: " + response.statusCode());
            System.out.println("Response body: " + response.body());
        }
    }

    
    public void run() {
    	while (true) {
    		
    	}
    }


}
