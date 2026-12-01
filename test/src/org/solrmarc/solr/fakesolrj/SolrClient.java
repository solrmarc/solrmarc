package org.solrmarc.solr.fakesolrj;

import java.util.Collection;

import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.params.SolrParams;

/**
 * Test fixture standing in for the base class of all real solrj clients
 * (org.apache.solr.client.solrj.SolrClient). It has the same simple name,
 * because SolrCoreLoader identifies the base class by its name, and it
 * declares the methods which SolrClientProxy looks up by reflection.
 */
public abstract class SolrClient
{
    public Object add(SolrInputDocument doc)
    {
        return null;
    }

    public Object add(Collection<SolrInputDocument> docs)
    {
        return null;
    }

    public Object commit()
    {
        return null;
    }

    public Object optimize()
    {
        return null;
    }

    public Object deleteById(String id)
    {
        return null;
    }

    public Object query(SolrParams params)
    {
        return null;
    }
}
