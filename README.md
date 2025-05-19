# sr2-AgentFlopBox-Engels-Hely

Application cliente pour la plate-forme FlopBox 

Engels Redwane <br>
Hely Angel 

20/05/2025

## Introduction 

Cett application permet de synchroniser des réperoires locals avec des répertoires de serveurs FTP et inversement.

## Instruction de build et d'exécution

Dans un premier terminal : 

- se mettre dans le dossier **FlopBox-server**
- lancez la commande `mvn package` 
- lancez la commande `mvn exec:java` 

Dans un second terminal : 

- se mettre dans le dossier **FlopBox-agent** 
- lancer la commande curl : `curl http://localhost:8080/users -X POST -H "Content-type: application/json" -d '{"username" : "<username>", "password" : "<password>"}'` pour créer un utilisateur flopBox 
- lancer la commande curl : `curl http://localhost:8080/bob/ftp -X POST -H "Content-type: application/json" -d '{"username" : "<username>", "alias" : "<alias>", "host" : "<addresse_ip>", "port" : "<port>"}'` pour ajouter un serveur FTP

Les commandes curls disponible sont dans le répertoire **FlopBox-server/docs**

Dans le même terminal ou dans un autre : 
- lancer la commande : `mvn clean package`
- lancer la commande : `java -jar .\target\Agent-jar-with-dependencies.jar http://localhost:8080 <username> <password> config.csv`

le fichier **config.csv** contient respectivement l'alias, le nom d'utilisateur et le mot de passe du serveur ftp.<br>
Les répertoires locaux se trouvent dans le dossier **FlopBox-agent/data**.

## Code Samples


Méthode pour parcourir l’arborescence et inscrire chaque dossier dans le WatchService.
```java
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
```

Algorithme de routage des évènements du WatchKey vers les bonnes actions.
```java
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
```

Méthode permettant la synchronisation des répertoires distant vers les répertoires locaux correspondant.

```java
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
```

Usage de ScheduledExecutorService et du thread watcher pour garder l’UI réactive et effectué la synchfonisation comme un tâche.
```java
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
```

## Diagramme de classes

![](./FlopBox-agent/docs/images/diagram_class.svg)

## Démonstration 

[lien démonstration](https://nextcloud.univ-lille.fr/index.php/s/qz9DNx57d6oYoeS)

