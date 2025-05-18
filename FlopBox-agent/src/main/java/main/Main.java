package main;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import client.Client;

/**
 * The main class of the agent
 */
public class Main {

    /**
     * Read the content of the csv file given in the parameter to create the list of ftp server
     */
	public static Map<String,String[]> getAliasMap(String configcsv) throws IOException {
		HashMap<String,String[]> aliasMap = new HashMap<>();
        try(BufferedReader buffer = new BufferedReader(new FileReader(configcsv))) {
            String line;
            while ((line = buffer.readLine()) != null) {
                String[] values = line.split(",");
                if (values.length == 3 && (!Objects.equals(values[0], "alias") && !Objects.equals(values[1], "username")) ) {
                	String[] val = {values[1], values[2]};
                    aliasMap.put(values[0], val);
                }
            }
        }
        return aliasMap;
	}

    /**
     * create an instance of Client with the four parameters given
     * @param args 1. the url of the flopbox proxy
     *             2. the username registered in the flopbox proxy
     *             3. the password registered in the flopbox proxy
     *             4. the csv file containing the information of the ftp servers.
     * @throws IOException if the connexion fails
     */
    public static void main(String[] args) throws IOException {
        if (args.length != 4){
            System.out.println("There is one or multiple missing argument(s)" );
            System.out.println("Please verify the information given :");
            System.out.println("1. the url of the flopbox proxy");
            System.out.println("2. the username registered in the flopbox proxy");
            System.out.println("3. the password registered in the flopbox proxy");
            System.out.println("4. the csv fil containing the information of the ftp servers");
        }
        else {
            String url = args[0];
            String username = args[1];
            String password = args[2];
            String configcsv = args[3];
            Map<String, String[]> aliasMap = getAliasMap(configcsv);
            Client client = new Client(url, username, password);
            client.setFTPList(aliasMap);
            client.run();
        }
    }
}
