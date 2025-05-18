package com.example.flopbox.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPFile;

import com.example.flopbox.exceptionmapper.exception.AuthenticationException;
import com.example.flopbox.models.FTPModel;
import com.example.flopbox.models.FTPRequestModel;
import com.example.flopbox.models.FileMetadata;
import com.example.flopbox.repository.FTPRepository;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

@Singleton
public class FTPService {
	
	private FTPRepository ftpRepo;
	
	@Inject
	public FTPService(FTPRepository ftpRepo) {
		this.ftpRepo = ftpRepo;
	}
	
	
	/**
	 * Add a FTP Server for a user in the database.
	 * @param ftp
	 * @return
	 * @throws SQLException
	 */
	public boolean addFTPServer(FTPModel ftp) throws SQLException {
		return this.ftpRepo.addFTPServer(ftp);
	}
	
	/**
	 * Delete a FTP Server of a user in the database.
	 * @param alias
	 * @param username
	 * @return
	 * @throws SQLException
	 */
	public boolean deleteFTPServer(String alias, String username) throws SQLException {
		return this.ftpRepo.deleteFTPServer(alias, username);
	}
	
	/**
	 * Modify features of a FTP Server of a user in the database.
	 * @param alias
	 * @param passwordFB
	 * @param ftpModel
	 * @return
	 * @throws SQLException
	 */
	public boolean modifyFTPServer(String alias, FTPModel ftpModel) throws SQLException {
		return this.ftpRepo.modifyAlias(alias, ftpModel.getUsername(), ftpModel.getAlias()) && 
				(this.ftpRepo.modifyPortAndHost(alias, ftpModel.getUsername(), ftpModel.getPort(), ftpModel.getHost()) ||
						this.ftpRepo.modifyPortAndHost(ftpModel.getAlias(), ftpModel.getUsername(), ftpModel.getPort(), ftpModel.getHost()));
	}
    
	
	/**
	 * get FTP Servers of a user.
	 * @return
	 * @throws SQLException
	 */
	public List<String> getAllFTPServer(String username) throws SQLException {
		return this.ftpRepo.getAllFTPServer(username);
	}

	/**
	 * get the tree structure of a FTP Server of a user. 
	 * @param alias
	 * @param user
	 * @return
	 * @throws SQLException
	 * @throws IOException
	 */
	public StringBuilder getFTPTree(String alias, String  username, String usernameFTP, String passwordFTP,String root) throws SQLException, IOException {
		FTPClient ftpClient = this.getFTPConnection(alias, username, usernameFTP, passwordFTP);
		StringBuilder treeStructure = new StringBuilder();
		this.createTreeStructure(ftpClient, root, 0, treeStructure, new ArrayList<>());
		ftpClient.logout();
		ftpClient.disconnect();
		return treeStructure;
	}
	
	/**
	 * Download a single file or a directory in a zip archive.
	 * @param alias
	 * @param user
	 * @param remotePath
	 * @return
	 * @throws IOException
	 * @throws SQLException
	 */
	public InputStream downloadStream(String alias, FTPRequestModel user, String remotePath) throws IOException, SQLException {
		FTPClient ftpClient = this.getFTPConnection(alias, user.getUsername(), user.getUsernameFTP(), user.getPasswordFTP());
		FTPFile[] files = ftpClient.listFiles(remotePath);
		try {
			if ( !ftpClient.changeWorkingDirectory(remotePath) ) {
				if (files.length == 1 && files[0].isFile()) {
					return this.downloadSingleFile(remotePath, ftpClient);
				}
				else {
					throw new IOException("Failed : Invalid file or directory");
				}
			}
			else {
				ftpClient.changeToParentDirectory();
			}
				try(ByteArrayOutputStream baos = new ByteArrayOutputStream();
						ZipOutputStream zipOut = new ZipOutputStream(baos)) {
					if (this.downloadDirectoryToZip(ftpClient, "", remotePath, zipOut)) {
						byte[] zipBytes = baos.toByteArray();
			            return new ByteArrayInputStream(zipBytes);
			        } else {
			            throw new IOException("Failed to zip directory");
			        }
				}
			
		} finally {
			ftpClient.logout();
			ftpClient.disconnect();
		}

	}
	
	/**
	 * Download an zip archive recursively
	 * @param ftpClient
	 * @param localPath
	 * @param remotePath
	 * @return
	 * @throws IOException
	 */
	public boolean downloadDirectoryToZip(FTPClient ftpClient, String localPath, String remotePath, ZipOutputStream zipOut) throws IOException {
		FTPFile[] files = ftpClient.listFiles(remotePath);
		
		for (FTPFile file : files) {
			String remoteFilePath = remotePath + "/" + file.getName();
			String localFilePath = localPath + File.separator + file.getName();
			if (file.isDirectory()) {
				if (!this.downloadDirectoryToZip(ftpClient, localFilePath, remoteFilePath, zipOut)) {
					return false;
				}
			}
			else {
				if (!this.downloadFileInZip(ftpClient, remoteFilePath, localFilePath, zipOut)) {
					return false;
				}
			}	
		}
		return true;
	}
	
	/**
	 * Download a single file.
	 * @param localFilePath
	 * @param remoteFilePath
	 * @param ftpClient
	 * @return
	 * @throws IOException
	 */
	public InputStream downloadSingleFile(String remotePath, FTPClient ftpClient) throws IOException {
		InputStream inputStream = ftpClient.retrieveFileStream(remotePath);
		if (inputStream == null) {
	        throw new IOException("Failed to retrieve the file: " + remotePath);
	    }
	    return inputStream; 
	}
	
	/**
	 * Download a file in a zip archive.
	 * @param ftpClient
	 * @param remoteFilePath
	 * @param localFilePath
	 * @param zipOut
	 * @return
	 * @throws IOException
	 */
	public boolean downloadFileInZip(FTPClient ftpClient, String remoteFilePath, String localFilePath, ZipOutputStream zipOut) throws IOException {
		InputStream inputStream = ftpClient.retrieveFileStream(remoteFilePath);
		if (inputStream == null) throw new IOException("Impossible to get the file FTP : " + remoteFilePath);
		zipOut.putNextEntry(new ZipEntry(localFilePath.replace("\\", "/")));
        byte[] buffer = new byte[4096];
        int bytesRead;
        while ((bytesRead = inputStream.read(buffer)) != -1) {
            zipOut.write(buffer, 0, bytesRead);
        }
        zipOut.closeEntry();
        inputStream.close();
        return ftpClient.completePendingCommand();
	}
	
	/**
	 * Claim the ftp connection then store a file on the ftp server.
	 * @param alias
	 * @param user
	 * @param fileInputStream
	 * @param remotePath
	 * @return
	 * @throws IOException
	 * @throws SQLException
	 */
	public boolean uploadFile(String alias, FTPRequestModel user, InputStream fileInputStream, String remotePath) throws IOException, SQLException {
		FTPClient ftpClient = this.getFTPConnection(alias, user.getUsername(), user.getUsernameFTP(), user.getPasswordFTP());
		try {
			System.out.println(remotePath);
			String remoteDirectory = (remotePath != null && remotePath.contains("/")) ? remotePath.substring(0, remotePath.lastIndexOf('/')) : null ;
			if (remoteDirectory != null && !ftpClient.changeWorkingDirectory(remoteDirectory)) {
				ftpClient.makeDirectory(remoteDirectory); 
	            ftpClient.changeWorkingDirectory(remoteDirectory);
			}
			return ftpClient.storeFile(remotePath, fileInputStream);
		} finally {
			ftpClient.logout();
			ftpClient.disconnect();
		}
	}
	
	
	/**
	 * Create the tree structure from files contain in the ftpClient recursively
	 * @param ftpClient
	 * @param path
	 * @param level
	 * @param treeStructure - the tree structure of the server ftp build in the method 
	 * @throws IOException
	 */
	public void createTreeStructure(FTPClient ftpClient, String path, int level, StringBuilder treeStructure, List<String> visitedPath) throws IOException {
		
        if (visitedPath.contains(path)) {
            return;
        }
        
        visitedPath.add(path);
		FTPFile[] files = ftpClient.listFiles(path);

        for (FTPFile file : files) {
            if (!file.getName().equals(".") && !file.getName().equals("..")) {
                for (int i = 0; i < level; i++) {
                	treeStructure.append("  ");
                }

                treeStructure.append("|-- ").append(file.getName()).append("\n");

                if (file.isDirectory()) {
                    String newPath = path.endsWith("/") ? path + file.getName() : path + "/" + file.getName();
                    createTreeStructure(ftpClient, newPath, level + 1, treeStructure, visitedPath);
                }
            }
        }

	}
	
	/**
	 * Get the connection of the desired ftp server and set up in the passive mode and
	 * set the BINARY_FILE_TYPE for the connection.
	 * @param alias
	 * @param username
	 * @param usernameFTP
	 * @param passwordFTP
	 * @return 
	 * @throws IOException
	 * @throws SQLException
	 */
	public FTPClient getFTPConnection(String alias, String username, String usernameFTP, String passwordFTP) throws IOException, SQLException {
		Map<String, Object> hostAndPort = this.ftpRepo.getHostAndPort(alias, username);
		FTPClient ftpClient = new FTPClient();
		ftpClient.connect((String) hostAndPort.get("host"), (int) hostAndPort.get("port"));
		ftpClient.login(usernameFTP, passwordFTP);
		ftpClient.enterLocalPassiveMode();
		ftpClient.setFileType(FTP.BINARY_FILE_TYPE);
		return ftpClient;
	}
	
	/**
	 * Get the download folder depending on the os of the user, if the os is not supported the method return the 
	 * current dir
	 * @return
	 */
    public String getDownloadFolderPath() {
        String home = System.getProperty("user.home");
        String os = System.getProperty("os.name").toLowerCase();

        if (os.contains("win")) {
            return home + "\\Downloads\\";
        } else if (os.contains("mac")) {
            return home + "/Downloads/";
        } else if (os.contains("nux")) {
            return home + "/Downloads/";
        } 
        return System.getProperty("user.dir");
        
    }
    
    /**
     * Get the last part of a path segment.
     * @param path
     * @return
     */
    public String getLastPathSegment(String path) {
        String[] segments = path.split("[/\\\\]+");
        return segments.length > 0 ? segments[segments.length - 1] : "";
    }

    /**
     * Create a direcotry in a ftp server 
     * @param alias
     * @param user
     * @param path
     * @return
     * @throws IOException
     * @throws SQLException
     */
	public boolean mkdir(String alias, FTPRequestModel user, String path) throws IOException, SQLException {
		FTPClient ftpClient = this.getFTPConnection(alias, user.getUsername(), user.getUsernameFTP(), user.getPasswordFTP());
		return ftpClient.makeDirectory(path.replace("\\", "/"));
	}
	
	public boolean checkAuthentication(String username, String password) throws SQLException, AuthenticationException {
		if (!this.ftpRepo.checkAuthentication(username, password)) {
			throw new AuthenticationException("Failed to authenticate : incorrect username or password");
		}
		
		return true;
	}


	/**
	 * Delete a resource by checking if the resource is a directory of if it's a file. If the resource is a file so the
	 * methode remove recursively the content of the directory.  
	 * @param alias
	 * @param user
	 * @param remotePath
	 * @return
	 * @throws IOException
	 * @throws SQLException
	 */
	public boolean deleteResource(String alias, FTPRequestModel user, String remotePath) throws IOException, SQLException {
		FTPClient ftpClient = this.getFTPConnection(alias, user.getUsername(), user.getUsernameFTP(), user.getPasswordFTP());
		try {
			String currentDir = ftpClient.printWorkingDirectory();
			if (ftpClient.changeWorkingDirectory(remotePath)) {
				return ftpClient.changeWorkingDirectory(currentDir) && this.deleteDirectoryRecursive(ftpClient, remotePath) && ftpClient.removeDirectory(remotePath);
			}
			return ftpClient.deleteFile(remotePath);
		} finally {
			ftpClient.logout();
			ftpClient.disconnect();
		}
	}
	
	/**
	 * remove recursively the content of the directory dirPath
	 * @param ftpClient
	 * @param dirPath
	 * @return
	 * @throws IOException
	 */
    public boolean deleteDirectoryRecursive(FTPClient ftpClient, String dirPath) throws IOException {
        FTPFile[] files = ftpClient.listFiles(dirPath);
        for (FTPFile file : files) {
            String fullPath = dirPath + "/" + file.getName();
            if (file.isDirectory()) {
                return deleteDirectoryRecursive(ftpClient, fullPath) && ftpClient.removeDirectory(fullPath); 
            } else {
                if (!ftpClient.deleteFile(fullPath)) return false; 
            }
        }
        return true;
    }


    /**
     * Get a files list of the ftp server with meta data for each file.
     * @param alias
     * @param request
     * @return
     * @throws IOException
     * @throws SQLException
     */
	public List<FileMetadata> getFilesWithMetadata(String alias, FTPRequestModel request) throws IOException, SQLException {
		FTPClient ftpClient = this.getFTPConnection(alias, request.getUsername(), request.getUsernameFTP(), request.getPasswordFTP());
		List<FileMetadata> result = new ArrayList<>();
	    this.listFilesRecursive(ftpClient, "", result);
	    ftpClient.logout();
	    ftpClient.disconnect();
	    return result;
	}
	
	/**
	 * List each file in the ftp server and add his meta data in the a list.
	 * @param client
	 * @param baseDir
	 * @param result
	 * @throws IOException
	 */
	private void listFilesRecursive(FTPClient client, String baseDir, List<FileMetadata> result) throws IOException {
	    FTPFile[] files = client.listFiles(baseDir);

	    for (FTPFile file : files) {
	        String path = baseDir.isEmpty() ? file.getName() : baseDir + "/" + file.getName();

	        if (file.isDirectory()) {
	            listFilesRecursive(client, path, result);
	        } else if (file.isFile()) {
	            result.add(new FileMetadata(
	                path,
	                file.getSize(),
	                file.getTimestamp().toInstant().toString()
	            ));
	        }
	    }
	}

	/**
	 * Rename a file or directory on the FTP server.
	 * @param alias The alias of the FTP server in the DB
	 * @param user The user credentials (username, FTP username, FTP password)
	 * @param fromPath The current path of the file/directory
	 * @param toPath The new path (or name) of the file/directory
	 * @return true if rename was successful, false otherwise
	 * @throws IOException
	 * @throws SQLException
	 */
	public boolean rename(String alias, FTPRequestModel user, String fromPath, String toPath) throws IOException, SQLException {
		FTPClient ftpClient = this.getFTPConnection(alias, user.getUsername(), user.getUsernameFTP(), user.getPasswordFTP());
		try {
			ftpClient.deleteFile(toPath);
			return ftpClient.rename(fromPath, toPath);
		} finally {
			ftpClient.logout();
			ftpClient.disconnect();
		}
	}


}


