package org.solrmarc.driver;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
 * Tests that when a chunk of documents is rejected by Solr, ChunkIndexerWorker's
 * split-and-retry logic resends every record in the chunk, so that only the
 * genuinely bad record(s) are lost. No network or real Solr connection is involved.
 */
public class ChunkIndexerWorkerTest
{
    /** A SolrProxy that rejects any request containing one of the "bad" ids, and records the ids it accepted. */
    private static class FakeSolrProxy extends SolrProxy
    {
        final Set<String> badIds;
        final Set<String> accepted = Collections.synchronizedSet(new HashSet<String>());

        FakeSolrProxy(Set<String> badIds)
        {
            this.badIds = badIds;
        }

        @Override
        public int addDoc(RecordAndDoc document)
        {
            return addDocs(Collections.singletonList(document));
        }

        @Override
        public int addDocs(Collection<RecordAndDoc> docQ)
        {
            for (RecordAndDoc recDoc : docQ)
            {
                if (badIds.contains(recDoc.getRec().getControlNumber()))
                {
                    throw new SolrRuntimeException("bad document", new RuntimeException("rejected"));
                }
            }
            for (RecordAndDoc recDoc : docQ)
            {
                accepted.add(recDoc.getRec().getControlNumber());
            }
            return docQ.size();
        }

        @Override public void delete(String id) { }
        @Override public void commit(boolean optimize) { }
        @Override public QueryResponse query(SolrQuery params) { return null; }
    }

    private static List<RecordAndDoc> chunk(int size)
    {
        MarcFactory factory = MarcFactory.newInstance();
        List<RecordAndDoc> recDocs = new ArrayList<>(size);
        for (int i = 0; i < size; i++)
        {
            Record rec = factory.newRecord();
            rec.addVariableField(factory.newControlField("001", "rec" + i));
            RecordAndDoc recDoc = new RecordAndDoc(rec);
            SolrInputDocument doc = new SolrInputDocument();
            doc.addField("id", "rec" + i);
            recDoc.setDoc(doc);
            recDocs.add(recDoc);
        }
        return recDocs;
    }

    /**
     * Sends a chunk of the given size containing one bad record, and checks that
     * every other record reached Solr and exactly one failure was counted.
     */
    private static void assertOnlyBadRecordIsLost(int chunkSize, String badId)
    {
        FakeSolrProxy solr = new FakeSolrProxy(Collections.singleton(badId));
        Indexer indexer = new Indexer(new ArrayList<AbstractValueIndexer<?>>(), solr);
        new ChunkIndexerWorker("test", chunk(chunkSize), indexer.errQ, indexer).run();

        assertEquals("records accepted for chunk of " + chunkSize, chunkSize - 1, solr.accepted.size());
        assertFalse(solr.accepted.contains(badId));
        assertEquals("records counted as sent for chunk of " + chunkSize, chunkSize - 1, indexer.getCounts()[2]);
        assertEquals("records counted as failed for chunk of " + chunkSize, 1, indexer.getSolrErrorCount());
    }

    @Test
    public void chunkSizeDivisibleByFourLosesOnlyTheBadRecord()
    {
        assertOnlyBadRecordIsLost(40, "rec7");
    }

    @Test
    public void chunkSizeNotDivisibleByFourLosesOnlyTheBadRecord()
    {
        // 42 / 4 == 10, so before the fix only 40 of the 42 records were ever retried
        assertOnlyBadRecordIsLost(42, "rec7");
        assertOnlyBadRecordIsLost(43, "rec7");
        // the last records in the chunk are the ones that used to be dropped
        assertOnlyBadRecordIsLost(41, "rec40");
    }

    @Test
    public void largeChunkThatSplitsMoreThanOnceLosesOnlyTheBadRecord()
    {
        // 1001 -> sub-chunks of 251/251/251/248 -> each > 20, so split again
        assertOnlyBadRecordIsLost(1001, "rec500");
        assertOnlyBadRecordIsLost(1001, "rec1000");
    }

    @Test
    public void smallChunkIsRetriedOneByOne()
    {
        assertOnlyBadRecordIsLost(15, "rec14");
    }
}
