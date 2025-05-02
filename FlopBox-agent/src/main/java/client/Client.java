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
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Supplier;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class Client {

    private final String password;
    private final String username;
    private HttpClient client;
    // The url of the flopBox proxy
    private String path;
    private Map<String, String[]> ftpList;


    public Client(String url,String username,String password){
        this.username = username;
        this.password = password;
        this.path = url+"/" + this.username + "/ftp/";
        setup();

    }

    public void setup(){
        client = HttpClient.newHttpClient();
    }
    
    public void setFTPList(Map<String, String[]> ftpList) {
        this.ftpList = ftpList;
    }
    
    /**
     * For each alias registered, copy the files tree for the ftp server corresponding
     * @throws URISyntaxException
     * @throws IOException
     * @throws InterruptedException
     */
    public void copyFTP() throws URISyntaxException, IOException, InterruptedException {
        for(Entry<String, String[]> alias : ftpList.entrySet()){
        	this.createDirAlias(alias.getKey());
        	this.download(alias.getKey(), "/%2F");
        }
    }
    
    
    /**
     * Create a directory in the data directory for the alias
     * @param alias
     */
    public void createDirAlias(String alias) {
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
        		if(!dir.exists()) {
        			dir.mkdir();
        		}
        	}
        	while ((entry = zis.getNextEntry()) != null) {
                this.writeDataFromZip(entry, zis, dst);
        	}
    	}
    	pathResource.toFile().delete();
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


    public void uploadFile(String alias, 
    					   Supplier<? extends InputStream> streamSupplier, 
    					   String remotePath) throws URISyntaxException, IOException, InterruptedException {
    	HttpRequest request = HttpRequest.newBuilder()
    			.uri(new URI(this.path + alias + "/upl"))
    			.header("passwordFB", this.password)
                .header("usernameFTP", ftpList.get(alias)[0])
                .header("passwordFTP", ftpList.get(alias)[1])
                .header("remoteFilePath", remotePath)
    			.POST(HttpRequest.BodyPublishers.ofInputStream(streamSupplier))
    			.build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        System.out.println(response.statusCode());
        System.out.println(response.body()); 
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

    
    public void run() {
    	while (true) {
    		
    	}
    }


}
