package watcher;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.WatchService;
import java.util.function.Supplier;
import java.util.stream.Stream;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;

import client.Client;

public class Watcher {
	
	private Client c;
	private String alias;
	private WatchService watchService; 
	
	public Watcher(Client client, String alias) throws IOException {
		this.c = client;
		this.alias = alias;
		this.initWatchService();
	}
	
	public void initWatchService() throws IOException {
		this.watchService = FileSystems.getDefault().newWatchService();
		try (Stream<Path> paths = Files.walk(Paths.get(this.alias))) {
			paths.filter(Files::isDirectory)
			.forEach(path -> {
				try {
					path.register(watchService, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY);
				} catch (IOException e) {
					System.out.println("IOException for : " + path + "\n" + e.getMessage());
				}
			});
		}
	}
	
	public void watch() throws InterruptedException {
		while (true) {
			WatchKey key = this.watchService.take();
			for (WatchEvent<?> event : key.pollEvents()) {
                WatchEvent.Kind<?> kind = event.kind();
                Path fileName = (Path) event.context();
                if (kind == StandardWatchEventKinds.ENTRY_CREATE) {
                	
                }
                else if (kind == StandardWatchEventKinds.ENTRY_DELETE) {
                	
                } else if (kind == StandardWatchEventKinds.ENTRY_MODIFY) {
                	
                }
            }
            if (!key.reset()) {
                break; 
            }
		}
	}
	
	public void createResource(Path path) throws URISyntaxException, IOException, InterruptedException {
		if (Files.isDirectory(path)) {
//			this.c.mkdir(); TODO 
		}
		else if (Files.isRegularFile(path)) {
			this.c.uploadFile(alias, this.getStreamSupplierFromPath(path), path.toString());
		}
	}
	
	public Supplier<? extends InputStream> getStreamSupplierFromPath(Path path) {
		Supplier<InputStream> streamSupplier = () -> {
		    try {
		        return new FileInputStream(new File(path.toString()));
		    } catch (FileNotFoundException e) {
		        System.out.println("FIleNotFoundException for the watcher of " + this.alias + " with " + path);
		        return null;
		    }
		};
		return streamSupplier;
	}
	
	
	

}
