package org.solrmarc.solr.fakesolrj;

/**
 * Test fixture standing in for the intermediate base class of the HTTP
 * clients of newer solrj versions. Its name changes between versions (it is
 * HttpSolrClientBase in Solr 10.0 and HttpSolrClient in Solr 10.1), so
 * SolrCoreLoader must not depend on it.
 */
public abstract class HttpSolrClient extends SolrClient
{
}
