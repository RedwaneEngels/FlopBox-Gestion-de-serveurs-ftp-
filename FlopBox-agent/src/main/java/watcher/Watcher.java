package watcher;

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
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

import client.Client;
import manager.ManagerRepo;

/**
 * A thread that is in charge of watching any change in the local repository and to sync both the local and distant repository
 */
public class Watcher extends Thread{
	
	private final Client c;
	private final String alias;
	private final Path rootPath;
	private final WatchService watchService; 
	private final Map<WatchKey, Path> keyDirMap; 
	private final int id;
	private final ManagerRepo managerRepo;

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
		this.id = id;
		this.managerRepo = new ManagerRepo(this.alias);
	}
	
	/**
	 * Tell to ManagerRepo to create the repository to watch and register the content in the watching service.
	 * @throws URISyntaxException
	 * @throws IOException if the connexion fails
	 * @throws InterruptedException if the thread is interrupted
	 */
	public void setUp() throws URISyntaxException, IOException, InterruptedException {
		this.managerRepo.createDirAlias();
		this.download("/%2F");
		this.registerAllDirectory(this.rootPath);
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
			System.out.println("Watcher for : " + this.alias + " is ready");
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

	/**
	 * Ask the client to send a http request to download a file from the ftp server
	 * @param remotePath the path and name of the file to be downloaded
	 * @throws URISyntaxException if the path cannot be converted to a valid URI when interacting with the FTP server
	 * @throws IOException if the connexion fails
	 * @throws InterruptedException if the thread is interrupted
	 */
	public void download(String remotePath) throws URISyntaxException, IOException, InterruptedException {
		String filename = this.c.download(this.alias, remotePath);
		if (filename != null ) {
			this.managerRepo.moveAndInteractResource(filename);
		} 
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
	 * Launch the thread
	 */
	@Override
	public void run() {
		try {
			this.setUp();
			this.watch();
			this.c.removeWatcher(this.id);
		} catch (URISyntaxException | IOException | InterruptedException e) {
			System.out.println(e.getMessage());
		}
	}
	
	
	

}
