package org.solrmarc.solr;

import static org.junit.Assert.*;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.solrmarc.solr.fakesolrj.HttpJdkSolrClient;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Tests how SolrCoreLoader.loadRemoteSolrServer() decides whether the solrj
 * client which it created is a SolrClient. Like SolrCoreLoaderAuthTest, this
 * needs no real Solr instance: a tiny embedded HTTP server answers the
 * /admin/ping check, and fake classes stand in for the solrj client classes.
 */
public class SolrCoreLoaderClientClassTest
{
    private HttpServer pingServer;
    private String solrUrl;

    @Before
    public void startFakePingServer() throws IOException
    {
        pingServer = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        pingServer.createContext("/admin/ping", exchange -> respondOk(exchange));
        pingServer.start();
        solrUrl = "http://localhost:" + pingServer.getAddress().getPort();
    }

    @After
    public void stopFakePingServer()
    {
        if (pingServer != null)
        {
            pingServer.stop(0);
        }
    }

    private static void respondOk(HttpExchange exchange) throws IOException
    {
        byte[] body = "{\"status\":\"OK\"}".getBytes("UTF-8");
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream os = exchange.getResponseBody())
        {
            os.write(body);
        }
    }

    /**
     * Solr 10.1 renamed the parent class of HttpJdkSolrClient, so the client
     * must be accepted whatever the name of the class between it and
     * SolrClient is.
     */
    @Test
    public void clientWhichExtendsSolrClientIndirectlyIsAccepted()
    {
        SolrProxy proxy = SolrCoreLoader.loadRemoteSolrServer(solrUrl, HttpJdkSolrClient.Builder.class.getName(), true);
        assertTrue("expected a SolrClientProxy: " + proxy, proxy instanceof SolrClientProxy);
    }

    @Test
    public void classWhichIsNoSolrClientIsRejectedWithItsName()
    {
        try
        {
            SolrCoreLoader.loadRemoteSolrServer(solrUrl, FakeLegacyClient.class.getName(), true);
            fail("expected a SolrRuntimeException since this fake client is neither a SolrServer nor a SolrClient");
        }
        catch (SolrRuntimeException e)
        {
            assertTrue("message should explain the problem: " + e.getMessage(),
                e.getMessage().contains("isn't a SolrServer or a SolrClient"));
            assertTrue("message should name the class: " + e.getMessage(),
                e.getMessage().contains(FakeLegacyClient.class.getName()));
        }
    }
}
