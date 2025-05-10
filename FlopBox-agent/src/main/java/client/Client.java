package client;


import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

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
    public void copyFTP() throws URISyntaxException, IOException, InterruptedException {
    	int id = 0;
        for(Entry<String, String[]> alias : ftpList.entrySet()){
        	this.createDirAliasOrReplaceExisting(alias.getKey());
        	this.download(alias.getKey(), "/%2F");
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
    
    
    /**
     * Create or replace existing a directory in the data directory for the alias
     * @param alias
     */
    public void createDirAliasOrReplaceExisting(String alias) {
    	File dir = new File("data/" + alias);
    	if (dir.mkdirs()) {
    	    System.out.println("directory " + alias + " created");
    	} else {
    	    if (dir.exists()) {
    	        System.out.println("the directory " + alias + " already exists");
    	    } else {
    	        System.out.println("Error :  creation of the directory " + alias);
    	    }
    	}
    }
    
    /**
     * Move a resource in download into the directory `alias`. If the resource is a .zip, so the method unzip
     * the resource.
     * @param alias
     */
    public void moveAndInteractResource(String alias, String resource) {
    	String userHome = System.getProperty("user.home");
        Path src = Paths.get(userHome, "Downloads").resolve(resource);
    	Path dst = Paths.get("data/" + alias + "/" + resource);
    	try {
    		Files.move(src, dst, StandardCopyOption.REPLACE_EXISTING);
    		if (dst.toFile().getName().endsWith(".zip")) {
    			this.unzipResource(dst.toAbsolutePath());
    		}
    	} catch (IOException e) {
    		System.out.println("Error to move [" + resource + "]. The resource is potentially "
    				+ "in the Download directory");
    		e.printStackTrace();
    	}
    	
    }
    
    /**
     * unzip a resource in the pathResource.
     * @param pathResource
     * @throws IOException
     */
    public void unzipResource(Path pathResource) throws IOException {
    	try(FileInputStream fis = new FileInputStream(pathResource.toString());
    			ZipInputStream zis = new ZipInputStream(fis)) {
    		String resourceName = pathResource.getFileName().toString();
    		String dst = pathResource.toString().substring(0, pathResource.toString().lastIndexOf(".zip"));
    		ZipEntry entry;
        	if (!resourceName.substring(0, resourceName.length() - 4).equals("")) {
        		File dir = new File(dst);
        		if(dir.exists()) {
        			this.deleteRecursively(dir.toPath());
        		}
        		dir.mkdir();
        	}
        	while ((entry = zis.getNextEntry()) != null) {
                this.writeDataFromZip(entry, zis, dst);
        	}
    	}
    	if (!pathResource.toFile().delete()) System.out.println("Warning! The zip " + pathResource + " is still present");
    }
    
    /**
     * Write data from a zip in a file with the destination `dst`.
     * @param entry
     * @param zis
     * @param dst
     * @throws FileNotFoundException
     * @throws IOException
     */
    public void writeDataFromZip(ZipEntry entry, ZipInputStream zis, String dst) throws IOException {
        File file = new File(dst, entry.getName());
        File parentDir = file.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
        }
        if (entry.isDirectory()) {
            file.mkdirs();
        } else {
            try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(file))) {
                byte[] buffer = new byte[1024];
                int length;
                while ((length = zis.read(buffer)) > 0) {
                    bos.write(buffer, 0, length);
                }
            }
        }
    }
    
    
    /**
     * delete recursively a directory and his files.
     * @param path
     * @throws IOException
     */
    private void deleteRecursively(Path path) throws IOException {
        if (Files.isDirectory(path)) {
            try (DirectoryStream<Path> entries = Files.newDirectoryStream(path)) {
                for (Path entry : entries) {
                    deleteRecursively(entry);
                }
            }
        }
        Files.delete(path);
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
            request.addHeader("remoteFilePath", remotePath);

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
    public void download(String alias, 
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
            this.moveAndInteractResource(alias, filename);
            System.out.println("File downloaded successfully: " + filename);
        } else {
            System.out.println("Failed to download file. Status code: " + response.statusCode());
            System.out.println("Response body: " + response.body());
        }
    }
    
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
    		System.out.println("Directory created succesfully: " + dir);
    	}
    }
    
    public void deleteResource(String alias, String path) throws URISyntaxException, IOException, InterruptedException {
    	HttpRequest request = HttpRequest.newBuilder()
    			.uri(new URI(this.path + alias + "/del/" + path.replace("\\", "/")))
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
