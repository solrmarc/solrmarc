package org.solrmarc.solr.fakesolrj;

/**
 * Test fixture standing in for the HttpJdkSolrClient of Solr 10.1, which is
 * created by a nested Builder class and which extends SolrClient only
 * indirectly.
 */
public class HttpJdkSolrClient extends HttpSolrClient
{
    public static class Builder
    {
        public Builder(String url)
        {
        }

        public HttpJdkSolrClient build()
        {
            return new HttpJdkSolrClient();
        }
    }
}
