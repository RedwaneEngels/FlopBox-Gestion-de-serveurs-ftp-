package com.example.flopbox.main;

import java.io.IOException;
import java.net.URI;

import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.hk2.utilities.binding.AbstractBinder;
import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.glassfish.jersey.jackson.JacksonFeature;
import org.glassfish.jersey.server.ResourceConfig;

import com.example.flopbox.repository.FTPRepository;
import com.example.flopbox.repository.UserRepository;
import com.example.flopbox.service.FTPService;
import com.example.flopbox.service.UserService;

import jakarta.inject.Singleton;

/**
 * Main class.
 *
 */
public class Main {
	
    public static final String BASE_URI = "http://localhost:8080/";
    
    public static AbstractBinder getBinder() {
    	return new AbstractBinder() {
			
			@Override
			protected void configure() {
				bind(UserRepository.class).to(UserRepository.class).in(Singleton.class);
				bind(UserService.class).to(UserService.class).in(Singleton.class);
				bind(FTPRepository.class).to(FTPRepository.class).in(Singleton.class);
				bind(FTPService.class).to(FTPService.class).in(Singleton.class);
			}
		};
    }
    
    /**
     * Starts Grizzly HTTP server exposing JAX-RS resources defined in this application.
     * @return Grizzly HTTP server.
     */
    public static HttpServer startServer() {
    	
    	AbstractBinder binder = getBinder();
        // create a resource config that scans for JAX-RS resources and providers
        // in com.example.rest package
        final ResourceConfig rc = new ResourceConfig()
        		.packages("com.example.flopbox")
        		.register(JacksonFeature.class)
        		.register(binder)
        		.register("com.example.flopbox.exceptionmapper");

        // create and start a new instance of grizzly http server
        // exposing the Jersey application at BASE_URI
        return GrizzlyHttpServerFactory.createHttpServer(URI.create(BASE_URI), rc);
    }

    /**
     * Main method.
     * @param args
     * @throws IOException
     */
    @SuppressWarnings("deprecation")
	public static void main(String[] args) throws IOException {
        final HttpServer server = startServer();
        System.out.println(String.format("Jersey app started with WADL available at "
                + "%s\nHit enter to stop it...", BASE_URI));
        System.in.read();
        server.stop();
    }
}

