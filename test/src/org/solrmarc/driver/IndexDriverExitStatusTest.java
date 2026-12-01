package org.solrmarc.driver;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Collection;

import org.apache.solr.client.solrj.SolrQuery;
import org.apache.solr.client.solrj.response.QueryResponse;
import org.apache.solr.common.SolrInputDocument;
import org.junit.Test;
import org.marc4j.marc.MarcFactory;
import org.marc4j.marc.Record;
import org.solrmarc.index.indexer.AbstractValueIndexer;
import org.solrmarc.solr.SolrProxy;
import org.solrmarc.solr.SolrRuntimeException;

/**
 * Tests for the -url alias of -solrURL (as documented in how_to_run.txt), and for
 * counting records that could not be sent to Solr, which drives IndexDriver's
 * non-zero exit status. No network or real Solr connection is involved.
 */
public class IndexDriverExitStatusTest
{
    private static String parsedSolrURL(String... args)
    {
        IndexDriver driver = new IndexDriver(args);
        driver.processArgs(args, true);
        return (String) driver.options.valueOf("solrURL");
    }

    @Test
    public void allSpellingsOfTheSolrUrlOptionAreEquivalent()
    {
        assertEquals("stdout", parsedSolrURL("-solrURL", "stdout", "-config", "index.properties", "recs.mrc"));
        assertEquals("stdout", parsedSolrURL("-url", "stdout", "-config", "index.properties", "recs.mrc"));
        assertEquals("stdout", parsedSolrURL("-u", "stdout", "-config", "index.properties", "recs.mrc"));
        assertEquals("http://localhost:8983/solr/core",
                parsedSolrURL("-url", "http://localhost:8983/solr/core", "-config", "index.properties", "recs.mrc"));
    }

    /** A SolrProxy that either accepts or rejects every document. */
    private static class FakeSolrProxy extends SolrProxy
    {
        private final boolean reject;

        FakeSolrProxy(boolean reject)
        {
            this.reject = reject;
        }

        @Override
        public int addDoc(RecordAndDoc document)
        {
            if (reject) throw new SolrRuntimeException("401 Unauthorized", new RuntimeException("Bad credentials"));
            return 1;
        }

        @Override
        public int addDocs(Collection<RecordAndDoc> docQ)
        {
            if (reject) throw new SolrRuntimeException("401 Unauthorized", new RuntimeException("Bad credentials"));
            return docQ.size();
        }

        @Override public void delete(String id) { }
        @Override public void commit(boolean optimize) { }
        @Override public QueryResponse query(SolrQuery params) { return null; }
    }

    private static RecordAndDoc recordAndDoc(String id)
    {
        MarcFactory factory = MarcFactory.newInstance();
        Record rec = factory.newRecord();
        rec.addVariableField(factory.newControlField("001", id));
        RecordAndDoc recDoc = new RecordAndDoc(rec);
        SolrInputDocument doc = new SolrInputDocument();
        doc.addField("id", id);
        recDoc.setDoc(doc);
        return recDoc;
    }

    @Test
    public void rejectedRecordsAreCounted()
    {
        Indexer indexer = new Indexer(new ArrayList<AbstractValueIndexer<?>>(), new FakeSolrProxy(true));
        indexer.indexSingleDocument(recordAndDoc("rec1"));
        indexer.indexSingleDocument(recordAndDoc("rec2"));
        assertEquals(2, indexer.getSolrErrorCount());
    }

    @Test
    public void acceptedRecordsAreNotCounted()
    {
        Indexer indexer = new Indexer(new ArrayList<AbstractValueIndexer<?>>(), new FakeSolrProxy(false));
        indexer.indexSingleDocument(recordAndDoc("rec1"));
        assertEquals(0, indexer.getSolrErrorCount());
    }

    @Test
    public void threadSafeCopiesShareTheErrorCount()
    {
        Indexer indexer = new Indexer(new ArrayList<AbstractValueIndexer<?>>(), new FakeSolrProxy(true));
        Indexer copy = indexer.makeThreadSafeCopy();
        indexer.indexSingleDocument(recordAndDoc("rec1"));
        copy.indexSingleDocument(recordAndDoc("rec2"));
        assertEquals(2, indexer.getSolrErrorCount());
        assertEquals(2, copy.getSolrErrorCount());
    }
}
