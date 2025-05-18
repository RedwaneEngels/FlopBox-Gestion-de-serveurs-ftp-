package model;

/**
 * Class representing the metaData of file and directory
 */
public class FileMetadata {
	
    private String path;
    private long size;
    private String lastModified;

    public FileMetadata() {}
    
    public FileMetadata(String path, long size, String lastModified) {
    	this.path = path;
    	this.size = size;
    	this.lastModified = lastModified;
    }

	/**
	 * @return the path
	 */
	public String getPath() {
		return path;
	}

	/**
	 * @param path the path to set
	 */
	public void setPath(String path) {
		this.path = path;
	}

	/**
	 * @return the size
	 */
	public long getSize() {
		return size;
	}

	/**
	 * @param size the size to set
	 */
	public void setSize(long size) {
		this.size = size;
	}

	/**
	 * @return the lastModified
	 */
	public String getLastModified() {
		return lastModified;
	}

	/**
	 * @param lastModified the lastModified to set
	 */
	public void setLastModified(String lastModified) {
		this.lastModified = lastModified;
	}

}
