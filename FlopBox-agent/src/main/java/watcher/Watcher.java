package watcher;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import client.Client;
import model.FileMetadata;

/**
 * A thread that is in charge of watching any change in the local repository and to sync both the local and distant repository
 */
public class Watcher extends Thread{
	
	private final Client c;
	private final String alias;
	private final Path rootPath;
	private final WatchService watchService; 
	private final Map<WatchKey, Path> keyDirMap; 
	private Map<String, FileMetadata> remoteFilesData;
	private final int id;

	/**
	 * Create an instance of the waqtcher thread
	 * @param client the client to interact with flopbox
	 * @param alias the alias of the server ftp
	 * @param id the id of the watcher
	 * @throws IOException if connexion failed
	 */
	public Watcher(Client client, String alias, int id) throws IOException {
		this.c = client;
		this.alias = alias;
		this.rootPath = Paths.get("data", alias);
		this.watchService = FileSystems.getDefault().newWatchService();
		this.keyDirMap = new HashMap<>();
		this.remoteFilesData = new HashMap<>();
		this.id = id;
		this.createDirAlias();
	}
	
    /**
	 * @return the rootPath
	 */
	public Path getRootPath() {
		return rootPath;
	}

	/**
	 * @return the keyDirMap
	 */
	public Map<WatchKey, Path> getKeyDirMap() {
		return keyDirMap;
	}

	/**
	 * @return the remoteFilesData
	 */
	public Map<String, FileMetadata> getRemoteFilesData() {
		return remoteFilesData;
	}

	/**
	 * @param remoteFilesData the remoteFilesData to set
	 */
	public void setRemoteFilesData(Map<String, FileMetadata> remoteFilesData) {
		this.remoteFilesData = remoteFilesData;
	}

	/**
     * Create or replace existing a directory in the data directory for the alias
     * @param alias
     */
    public void createDirAlias() {
    	File dir = new File("data/" + this.alias);
    	if (dir.mkdirs()) {
    	    System.out.println("directory " + this.alias + " created");
    	} else {
    	    if (dir.exists()) {
    	        System.out.println("the directory " + this.alias + " already exists");
    	    } else {
    	        System.out.println("Error :  creation of the directory " + this.alias);
    	    }
    	}
    }
	
	/**
	 * Register all directories of the local repository in the watching service.
	 * @param start the path to the first repository
	 * @throws IOException if the connexion fails
	 */
	public void registerAllDirectory(Path start) throws IOException {
		try (Stream<Path> paths = Files.walk(start)) {
			paths.filter(Files::isDirectory)
			.forEach(path -> {
				try {
					this.registerSingleDirectory(start);
				} catch (IOException e) {
					System.out.println("IOException for : " + path + "\n" + e.getMessage());
				}
			});
		}
	}
	
	/**
	 * Register a single directory in the watching service.
	 * @param dir the directory to register
	 * @throws IOException if the connexion fails
	 */
	public void registerSingleDirectory(Path dir) throws IOException {
		WatchKey key = dir.register(this.watchService, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY);
		this.keyDirMap.put(key, dir);
	}
	
	/**
	 * Montoring the local repository
	 * @throws InterruptedException if the thread is interrupted
	 * @throws URISyntaxException
	 * @throws IOException if the connexion fails
	 */
	public void watch() throws URISyntaxException, IOException, InterruptedException {
		while (true) {
			WatchKey key = this.watchService.take();
			Path dir = keyDirMap.get(key);
			if (dir != null) {
				this.handleWatchEvent(key, dir);
			}
            if (!key.reset()) {
            	this.keyDirMap.remove(key);
                if (this.keyDirMap.isEmpty()) break;
            }
		}
	}
	
	/**
	 * handle event of a watchkey and trigger action corresponding. 
	 * ENTRY_CREATE || ENTRY_MODIFY -> create resource 
	 * ENTRY_DELET -> delete resource
	 * @param key the WatchKey representing the set of events to process
	 * @param dir the base directory being watched; used to resolve the full path of the changed resource
	 * @throws URISyntaxException if the path cannot be converted to a valid URI when interacting with the FTP server
	 * @throws IOException if the connexion fails
	 * @throws InterruptedException if the thread is interrupted
	 */
	public void handleWatchEvent(WatchKey key, Path dir) throws URISyntaxException, IOException, InterruptedException {
		for (WatchEvent<?> event : key.pollEvents()) {
            WatchEvent.Kind<?> kind = event.kind();
            Path resourceLocalPath = dir.resolve((Path) event.context());
            Path resourceFTPPath = this.rootPath.relativize(resourceLocalPath);
            if (kind == StandardWatchEventKinds.ENTRY_CREATE || kind == StandardWatchEventKinds.ENTRY_MODIFY) {
            	this.createResource(resourceLocalPath, resourceFTPPath);
            }
            else if (kind == StandardWatchEventKinds.ENTRY_DELETE) {
            	this.deleteResource(resourceFTPPath);
            } 
        }
	}
	
	/**
	 * Tell to the client to send a request to create a new resource.
	 * @param resourceLocalPath the path to the resource in the local repository
	 * @param resourceFTPPath the path to create the resource in the ftp server
	 * @throws URISyntaxException if the path cannot be converted to a valid URI when interacting with the FTP server
	 * @throws IOException if the connexion fails
	 * @throws InterruptedException if the thread is interrupted
	 */
	public void createResource(Path resourceLocalPath, Path resourceFTPPath) throws URISyntaxException, IOException, InterruptedException {
		if (Files.isDirectory(resourceLocalPath)) {
			this.c.mkdir(this.alias, resourceFTPPath.toString()); 
			this.registerSingleDirectory(resourceLocalPath);
		}
		else if (Files.isRegularFile(resourceLocalPath)) {
			this.c.uploadFile(this.alias, this.getStreamSupplierFromPath(resourceLocalPath), resourceFTPPath.toString());
		}
	}

	/**
	 * Ask the client to send a http request to delete a file in the ftp server
	 * @param resourceFTPPath the path and name of the file to delete
	 * @throws URISyntaxException if the path cannot be converted to a valid URI when interacting with the FTP server
	 * @throws IOException if the connexion fails
	 * @throws InterruptedException if the thread is interrupted
	 */
	public void deleteResource(Path resourceFTPPath) throws URISyntaxException, IOException, InterruptedException {
		this.c.deleteResource(alias, resourceFTPPath.toString());
	}


	public Supplier<? extends InputStream> getStreamSupplierFromPath(Path path) {
		return () -> {
		    try {
		        return new FileInputStream(path.toFile());
		    } catch (FileNotFoundException e) {
		        System.out.println("FileNotFoundException for the watcher of " + this.alias + " with " + path);
		        return InputStream.nullInputStream();
		    }
		};
	}
	
	/**
	 * Synchronize the alias repository with the ftp server repository
	 * @throws IOException
	 * @throws InterruptedException
	 * @throws URISyntaxException
	 */
	public void sync() throws IOException, InterruptedException, URISyntaxException {
        List<FileMetadata> remoteFiles = this.c.getRemoteListingMetaData(this.alias);
		remoteFiles.removeIf(file -> file.getPath().startsWith("deleted/"));
        Map<String, FileMetadata> newRemoteFilesData = remoteFiles.stream()
                .collect(Collectors.toMap(FileMetadata::getPath, f -> f));
        Map<String, Path> localFiles = new HashMap<>();
        
        try (Stream<Path> paths = Files.walk(this.rootPath)) {
        	paths.filter(Files::isRegularFile)
        		 .forEach(path -> 
        		 localFiles.put(
        				 this.rootPath.relativize(path).toString().replace("\\", "/"), 
        				 path));
        }
        this.downloadNewFilesFromRemoteFiles(remoteFiles);
        this.removeLocalFileNotPresentInTheFTPServer(newRemoteFilesData, localFiles);
        this.remoteFilesData = newRemoteFilesData;
        this.registerAllDirectory(this.rootPath);
    }

	/**
	 * Remove files that not found in the remote files data get on the ftp server 
	 * @param newRemoteFilesData
	 * @param localFiles
	 * @throws IOException
	 */
	public void removeLocalFileNotPresentInTheFTPServer(Map<String, FileMetadata> newRemoteFilesData, Map<String, Path> localFiles)
			throws IOException {
		for (Map.Entry<String, Path> localRelPath : localFiles.entrySet()) {
            if (!newRemoteFilesData.containsKey(localRelPath.getKey())) {
                System.out.println("deletion of : " + localRelPath.getKey());
                Files.deleteIfExists(localFiles.get(localRelPath.getKey()));
            }
        }
	}

	/**
	 * Download new files found in the remote files data get on the ftp server 
	 * @param remoteFiles
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws InterruptedException
	 */
	public void downloadNewFilesFromRemoteFiles(List<FileMetadata> remoteFiles) throws URISyntaxException, IOException, InterruptedException {
		for (FileMetadata remote : remoteFiles) {
        	Path targetPath = this.rootPath.resolve(remote.getPath());
        	FileMetadata localPath = this.remoteFilesData.get(remote.getPath());
            if (localPath == null || !localPath.getLastModified().equals(remote.getLastModified())) {
                System.out.println("Download of : " + remote.getPath());
                this.c.download(alias, "/" + remote.getPath(), targetPath);
            }
        }
	}


	/**
	 * Launch the thread
	 */
	@Override
	public void run() {
		try {
			ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
			Runnable task = () -> {
				try {
					this.sync();
				} catch (IOException | InterruptedException | URISyntaxException e) {
					e.printStackTrace();
				}
			};
			scheduler.scheduleAtFixedRate(task, 0, 10, TimeUnit.SECONDS);
			this.watch();
			this.c.removeWatcher(this.id);
		} catch (URISyntaxException | IOException | InterruptedException e) {
			System.out.println(e.getMessage());
		}
	}

	
	
	

}
