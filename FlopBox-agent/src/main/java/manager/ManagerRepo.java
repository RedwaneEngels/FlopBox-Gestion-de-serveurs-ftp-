package manager;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Handle the local directory
 */
public class ManagerRepo {
	
	private final String alias;

	/**
	 * Create an instance of the ManagerRepo of the local directory corresponding of the alias ftp server
	 * @param alias the ftp server
	 */
	public ManagerRepo(String alias) {
		this.alias = alias;
	}

    /**
     * Create or replace existing a directory in the data directory for the alias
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
     * Move a resource in download into the directory `alias`. If the resource is a .zip, so the method unzip
     * the resource.
     * @param resource the resource to move
     */
    public void moveAndInteractResource(String resource) {
    	String userHome = System.getProperty("user.home");
        Path src = Paths.get(userHome, "Downloads").resolve(resource);
    	Path dst = Paths.get("data/" + this.alias + "/" + resource);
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
     * Create parent directory of a file and move this file in the alias repository
     * @param File
     * @throws IOException 
     */
    public void createParentDirectoriesAndMoveFile(Path targetPath, String File) throws IOException {
    	Files.createDirectories(targetPath.getParent());
//    	Files.move(src, dst, StandardCopyOption.REPLACE_EXISTING);
    	
    }
    
    /**
     * unzip a resource in the pathResource.
     * @param pathResource the resource to unzip
     * @throws IOException if the connexion failed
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
     * @param path the path to the directory to delete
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

}
