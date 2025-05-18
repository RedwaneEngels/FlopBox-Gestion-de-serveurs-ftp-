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
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Supplier;
import java.util.stream.Collectors;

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

/**
 * Handle all the connexion with the flopbox proxy
 */
public class Client {

    private final String password;
    private final String username;
    private HttpClient client;
    // The url of the flopBox proxy
    private String path;
    private Map<String, String[]> ftpList;
    private List<Watcher> watchers;

    /**
     * Create a client instance with an URL ( Flopbox URL), the flopbox username and password
     *
     * @param url      the url of flopbox proxy
     * @param username the username registered in flopbox
     * @param password the password registered in flopbox
     */
    public Client(String url, String username, String password) {
        this.username = username;
        this.password = password;
        this.path = url + "/" + this.username + "/ftp/";
        this.watchers = new ArrayList<>();
        this.client = HttpClient.newHttpClient();

    }

    /**
     * Setup the list of the ftp servers to connect to
     *
     * @param ftpList a map that correspond to the ftp servers
     */
    public void setFTPList(Map<String, String[]> ftpList) {
        this.ftpList = ftpList;
    }

    /**
     * Create a watcher for each server ftp on the ftpList
     * @throws IOException if connexion failed
     */
    public void initWatchers() throws IOException {
    	int id = 0;
        for(Entry<String, String[]> alias : ftpList.entrySet()){
        	Watcher w = new Watcher(this, alias.getKey(), id++);
        	this.watchers.add(w);
        	w.start();
        }
    }
    
    /**
     * Join the  thread watcher and remove from the watcher list.
     * @param id the id of the thread watcher
     * @throws InterruptedException
     */
    public void removeWatcher(int id) throws InterruptedException {
    	Watcher w = this.watchers.get(id);
    	w.join();
    	this.watchers.remove(id);
    }

    /**
     * Get from a server ftp the list of MetaData of each file in the server
     * @param alias the alias of the ftp server
     * @return a list of FileMetadata
     * @throws IOException if connexion failed
     * @throws InterruptedException if the thread is interrupted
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

    /**
     * Do a http request to the flopbox proxy to upload a file in the alias ftp server
     * @param alias the ftp server where to upload the file
     * @param streamSupplier a supplier that provides an InputStream of the file to upload.
     * @param remotePath the path where to upload the file
     * @throws IOException if connexion failed
     */
    public void uploadFile(String alias, 
    					   Supplier<? extends InputStream> streamSupplier, 
    					   String remotePath) throws IOException {
    	remotePath = remotePath.replace("\\", "/");
        if (!remotePath.startsWith("/")) remotePath = "/" + remotePath;
    	try (CloseableHttpClient httpClient = HttpClientBuilder.create().build()) {
    		HttpPost request = new HttpPost(this.path + alias + "/upl");
            request.addHeader("passwordFB", this.password);
            request.addHeader("usernameFTP", ftpList.get(alias)[0]);
            request.addHeader("passwordFTP", ftpList.get(alias)[1]);
            request.addHeader("remoteFilePath", this.getEncoededPath(remotePath));

            HttpEntity requestEntity = MultipartEntityBuilder.create()
                    .addBinaryBody("file", streamSupplier.get(), ContentType.DEFAULT_BINARY, this.getEncoededPath(remotePath))
                    .build();
            request.setEntity(requestEntity);
            try(@SuppressWarnings("deprecation")
			CloseableHttpResponse response = httpClient.execute(request)) {
            	if (response.getCode() == 200) {
            		System.out.println(response.getCode() + ". File uploaded succesfully");
            	}
            }
    	}
    }
    
    /**
     * Send a http request to download a resource with the path in a ftp server corresponding to the alias 
     * @param alias the ftp server to download from
     * @param path the path of the file in the local directory
     * @throws URISyntaxException
     * @throws IOException if connexion fail
     * @throws InterruptedException if the thread is interrupted
     */
    public void download(String alias, 
    					   String remotePath,
    					   Path targetPath) throws URISyntaxException, IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(this.path + alias + "/dl/" + this.getEncoededPath(remotePath)))
                .header("passwordFB", this.password)
                .header("usernameFTP", ftpList.get(alias)[0])
                .header("passwordFTP", ftpList.get(alias)[1])
                .GET()
                .build();
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() == 200) {
            Files.createDirectories(targetPath.getParent());
            Files.copy(response.body(), targetPath, StandardCopyOption.REPLACE_EXISTING);
            System.out.println(response.statusCode() + ". File downloaded successfully: " + remotePath);
        } else {
            System.out.println(response.statusCode() + ". Failed to download file. Status code: " + response.statusCode());
        }
    }
    
    /**
     * Send a http request to create a repository. 
     * @param alias
     * @param dir
     * @throws URISyntaxException
     * @throws IOException
     * @throws InterruptedException
     */
    public void mkdir(String alias, String dir) throws URISyntaxException, IOException, InterruptedException {
    	HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(this.path + alias + "/mkdir/" + dir.replace("\\", "/")))
                .header("passwordFB", this.password)
                .header("usernameFTP", ftpList.get(alias)[0])
                .header("passwordFTP", ftpList.get(alias)[1])
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
    	HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
    	if (response.statusCode() == 200) {
    		System.out.println(response.statusCode() + ". Directory created succesfully: " + dir);
    	}
    }

    /**
     * Send a http request to the flopbox proxy to delete a file/directory from the alias server ftp
     * @param alias the server ftp where to delete a resource
     * @param path the path to where the resource is placed
     * @throws URISyntaxException
     * @throws IOException the connexion failed
     * @throws InterruptedException if the thread is interrupted
     */
    public void deleteResource(String alias, String path) throws URISyntaxException, IOException, InterruptedException {

        this.mkdir(alias,"deleted");
        String fixedPath = path.replace("\\", "/");
        
        String newPathHeader = "deleted/" + fixedPath.substring(fixedPath.lastIndexOf('/') + 1);
        System.out.println(this.getEncoededPath(fixedPath));

    	HttpRequest request = HttpRequest.newBuilder()
    			.uri(new URI(this.path + alias + "/rena/" + this.getEncoededPath(fixedPath)))
    			.header("passwordFB", this.password)
                .header("usernameFTP", ftpList.get(alias)[0])
                .header("passwordFTP", ftpList.get(alias)[1])
                .header("newPath",newPathHeader)
                .method("PATCH", HttpRequest.BodyPublishers.noBody())
                .build();
    	HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
    	if (response.statusCode() == 200) {
    		System.out.println(response.statusCode() + ". Resource deleted succesfully: " + path);
    	}
    }
    
    /**
     * Send a http request to the flopbox proxy to delete a file/directory from the alias server ftp
     * @param alias the server ftp where to delete a resource
     * @param path the path to where the resource is placed
     * @throws URISyntaxException
     * @throws IOException the connexion failed
     * @throws InterruptedException if the thread is interrupted
     */
    public void renameResource(String alias, String path) throws URISyntaxException, IOException, InterruptedException {

        this.mkdir(alias,"deleted");
        String fixedPath = path.replace("\\", "/");
        
        String newPathHeader = "deleted/" + fixedPath.substring(fixedPath.lastIndexOf('/') + 1);
        System.out.println(this.getEncoededPath(fixedPath));

    	HttpRequest request = HttpRequest.newBuilder()
    			.uri(new URI(this.path + alias + "/rena/" + this.getEncoededPath(fixedPath)))
    			.header("passwordFB", this.password)
                .header("usernameFTP", ftpList.get(alias)[0])
                .header("passwordFTP", ftpList.get(alias)[1])
                .header("newPath",newPathHeader)
                .method("PATCH", HttpRequest.BodyPublishers.noBody())
                .build();
    	HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
    	if (response.statusCode() == 200) {
    		System.out.println(response.statusCode() + ". Resource deleted succesfully: " + path);
    	}
    }


	public String getEncoededPath(String path) {
		return Arrays.stream(path.split("/"))
	            .map(s -> URLEncoder.encode(s, StandardCharsets.UTF_8))
	            .collect(Collectors.joining("/"));
	}


    /**
     * Start the client
     * @throws IOException if the connexion fails
     */
    public void run() throws IOException {
    	this.initWatchers();
    	while (true) {
    		
    	}
    }


}
