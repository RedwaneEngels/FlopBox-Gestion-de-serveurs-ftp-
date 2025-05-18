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

public class Watcher extends Thread{
	
	private final Client c;
	private final String alias;
	private final Path rootPath;
	private final WatchService watchService; 
	private final int id;
	// Dictonary of the path and data of the file corresponding to the path.
	private Map<String, FileMetadata> remoteFilesData;
	private Map<WatchKey, Path> keyDirMap; 
	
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
	 * Register all direcoties of the local repository in the watching service.
	 * @param start 
	 * @throws IOException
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
	 * @param dir
	 * @throws IOException
	 */
	public void registerSingleDirectory(Path dir) throws IOException {
		WatchKey key = dir.register(this.watchService, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY);
		this.keyDirMap.put(key, dir);
	}
	
	/**
	 * Montoring the local repository
	 * @throws InterruptedException
	 * @throws URISyntaxException
	 * @throws IOException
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
	 * @param key
	 * @param dir
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws InterruptedException
	 */
	public void handleWatchEvent(WatchKey key, Path dir) throws URISyntaxException, IOException, InterruptedException {
		for (WatchEvent<?> event : key.pollEvents()) {
            WatchEvent.Kind<?> kind = event.kind();
            Path resourceLocalPath = dir.resolve((Path) event.context());
            Path resourceFTPPath = this.rootPath.relativize(resourceLocalPath);
            System.out.println(kind);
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
	 * @param path
	 * @param resourceFTPPath 
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws InterruptedException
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
	 * Tell to client to send a request to delete a new resource. 
	 * @param resourceLocal
	 * @param resourceFTPPath
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws InterruptedException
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
			scheduler.scheduleAtFixedRate(task, 0, 30, TimeUnit.SECONDS);
			this.watch();
			this.c.removeWatcher(this.id);
		} catch (URISyntaxException | IOException | InterruptedException e) {
			System.out.println(e.getMessage());
		}
	}
	
	
	

}
