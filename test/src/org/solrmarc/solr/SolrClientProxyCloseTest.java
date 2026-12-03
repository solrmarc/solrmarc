package org.solrmarc.solr;

import static org.junit.Assert.*;

import java.io.IOException;

import org.junit.Test;
import org.solrmarc.solr.fakesolrj.SolrClient;

/**
 * Tests that SolrClientProxy.close() closes the underlying solrj client exactly
 * once. Closing the client is what shuts down its thread pools; without it, the
 * non-daemon request-body threads of Solr 10.1's HttpJdkSolrClient keep the JVM
 * alive for 60 seconds after indexing has finished.
 */
public class SolrClientProxyCloseTest
{
    public static class CloseableClient extends SolrClient
    {
        public int closeCount = 0;

        public void close() throws IOException
        {
            closeCount++;
        }
    }

    public static class ClientWithoutClose extends SolrClient
    {
    }

    public static class ClientWhoseCloseFails extends SolrClient
    {
        public void close() throws IOException
        {
            throw new IOException("connection reset");
        }
    }

    @Test
    public void closeClosesTheClientExactlyOnce()
    {
        CloseableClient client = new CloseableClient();
        SolrClientProxy proxy = new SolrClientProxy(client);
        assertEquals(0, client.closeCount);
        proxy.close();
        assertEquals(1, client.closeCount);
        proxy.close();
        assertEquals("a second close() must not close the client again", 1, client.closeCount);
    }

    @Test
    public void clientWithoutCloseMethodIsIgnored()
    {
        new SolrClientProxy(new ClientWithoutClose()).close();
    }

    @Test
    public void failureWhileClosingIsReportedWithItsCause()
    {
        try
        {
            new SolrClientProxy(new ClientWhoseCloseFails()).close();
            fail("expected a SolrRuntimeException");
        }
        catch (SolrRuntimeException e)
        {
            assertTrue("cause should be the client's own exception: " + e.getCause(),
                e.getCause() instanceof IOException && "connection reset".equals(e.getCause().getMessage()));
        }
    }

    @Test
    public void defaultCloseOfOtherProxiesDoesNothing()
    {
        new DevNullProxy().close();
    }
}
