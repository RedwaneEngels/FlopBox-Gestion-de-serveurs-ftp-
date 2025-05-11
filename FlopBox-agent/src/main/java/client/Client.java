package client;


import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Supplier;

import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.entity.mime.MultipartEntityBuilder;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpEntity;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import model.FileMetadata;
import watcher.Watcher;

public class Client {

    private final String password;
    private final String username;
    private HttpClient client;
    // The url of the flopBox proxy
    private String path;
    private Map<String, String[]> ftpList;
    private List<Watcher> watchers;


    public Client(String url,String username,String password){
        this.username = username;
        this.password = password;
        this.path = url+"/" + this.username + "/ftp/";
        this.watchers = new ArrayList<>();
        this.client = HttpClient.newHttpClient();

    }
    
    public void setFTPList(Map<String, String[]> ftpList) {
        this.ftpList = ftpList;
    }
    
    /**
     * For each alias registered, copy the files tree for the ftp server corresponding and create a watcher as a thread 
     * to monitor files.
     * @throws URISyntaxException
     * @throws IOException
     * @throws InterruptedException
     */
    public void copyFTP() throws IOException {
    	int id = 0;
        for(Entry<String, String[]> alias : ftpList.entrySet()){
        	Watcher w = new Watcher(this, alias.getKey(), id++);
        	this.watchers.add(w);
        	w.start();
        }
    }
    
    /**
     * Join the the thread watcher and remove from the watcher list.
     * @param id
     * @throws InterruptedException
     */
    public void removeWatcher(int id) throws InterruptedException {
    	Watcher w = this.watchers.get(id);
    	w.join();
    	this.watchers.remove(id);
    }

//    public List<Map<String, Object>> getContentMainDirectory(String alias, String username, String password)throws URISyntaxException, IOException, InterruptedException{
//        HttpRequest request = HttpRequest.newBuilder()
//                .uri(new URI(this.path + alias + "/content"))
//                .header("passwordFB", this.password)
//                .header("usernameFTP", username)
//                .header("passwordFTP", password)
//                .GET()
//                .build();
//        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
//        ObjectMapper objectMapper = new ObjectMapper();
//        List<Map<String, Object>> fileList = objectMapper.readValue(response.body(),
//                objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
//        return fileList;
//    }
//
//    public void downloadServerContent(String alias, String username,String password) throws URISyntaxException, IOException, InterruptedException {
//        List<Map<String, Object>> files = getContentMainDirectory(alias,username,password);
//
//        for(Map<String,Object> file : files){
//            downloadFile(alias, (String) file.get("name"));
//        }
//    }
    
    /**
     * Get the file list with meta of a ftp server 
     * @param alias
     * @return
     * @throws IOException
     * @throws InterruptedException
     */
    public List<FileMetadata> getRemoteListingMetaData(String alias) throws IOException, InterruptedException {
        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(this.path + alias + "/listing"))
                .header("passwordFB", this.password)
                .header("usernameFTP", ftpList.get(alias)[0])
                .header("passwordFTP", ftpList.get(alias)[1])
                .GET();
        HttpResponse<String> response = client.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());
        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(response.body(), new TypeReference<>() {});
    }


    public void uploadFile(String alias, 
    					   Supplier<? extends InputStream> streamSupplier, 
    					   String remotePath) throws IOException {
    	remotePath = remotePath.replace("\\", "/");
    	try (CloseableHttpClient httpClient = HttpClientBuilder.create().build()) {
    		HttpPost request = new HttpPost(this.path + alias + "/upl");
            request.addHeader("passwordFB", this.password);
            request.addHeader("usernameFTP", ftpList.get(alias)[0]);
            request.addHeader("passwordFTP", ftpList.get(alias)[1]);
            String safeRemotePath = URLEncoder.encode(remotePath, StandardCharsets.UTF_8);
            request.addHeader("remoteFilePath", safeRemotePath);
            //request.addHeader("remoteFilePath", remotePath);

            HttpEntity requestEntity = MultipartEntityBuilder.create()
                    .addBinaryBody("file", streamSupplier.get(), ContentType.DEFAULT_BINARY, remotePath)
                    .build();
            request.setEntity(requestEntity);
            try(@SuppressWarnings("deprecation")
			CloseableHttpResponse response = httpClient.execute(request)) {
            	 System.out.println(response.getCode());
            }
    	}
    }
    
    /**
     * Send a http request to download a resource with the path in a ftp server corresponding to the alias 
     * @param alias
     * @param path
     * @throws URISyntaxException
     * @throws IOException
     * @throws InterruptedException
     */
    public String download(String alias, 
    					   String path) throws URISyntaxException, IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(this.path + alias + "/dl" + path))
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
            	if (path.equals("/%2F")) filename = ".zip";
            	else filename = path.substring(path.lastIndexOf("/") + 1);
            }
            System.out.println("File downloaded successfully: " + filename);
            return filename;
        } else {
            System.out.println("Failed to download file. Status code: " + response.statusCode());
            System.out.println("Response body: " + response.body());
            return null;
        }
    }
    
    public void mkdir(String alias, String dir) throws URISyntaxException, IOException, InterruptedException {
    	HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(this.path + alias + "/mkdir/" + URLEncoder.encode(dir.replace("\\", "/"), StandardCharsets.UTF_8)))
                .header("passwordFB", this.password)
                .header("usernameFTP", ftpList.get(alias)[0])
                .header("passwordFTP", ftpList.get(alias)[1])
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
    	HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
    	if (response.statusCode() == 200) {
    		System.out.println("Directory created succesfully: " + dir);
    	}
    }
    
    public void deleteResource(String alias, String path) throws IOException, InterruptedException {
    	HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.path + alias + "/del/" + URLEncoder.encode(path.replace("\\", "/"), StandardCharsets.UTF_8)))
    			.header("passwordFB", this.password)
                .header("usernameFTP", ftpList.get(alias)[0])
                .header("passwordFTP", ftpList.get(alias)[1])
                .DELETE()
                .build();
    	HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
    	if (response.statusCode() == 200) {
    		System.out.println("Resource deleted succesfully: " + path);
    	}
    }

    
    public void run() throws URISyntaxException, IOException, InterruptedException {
    	this.copyFTP();
    	while (true) {
    		
    	}
    }


}
