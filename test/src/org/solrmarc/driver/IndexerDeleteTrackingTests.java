package org.solrmarc.driver;

import org.junit.Test;
import org.marc4j.MarcReader;
import org.marc4j.marc.DataField;
import org.marc4j.marc.MarcFactory;
import org.marc4j.marc.Record;
import org.mockito.Mockito;
import org.solrmarc.index.indexer.AbstractValueIndexer;
import org.solrmarc.index.indexer.ValueIndexerFactory;
import org.solrmarc.solr.SolrProxy;

import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class IndexerDeleteTrackingTests
{
    private static final ValueIndexerFactory factory =
        ValueIndexerFactory.initialize(new String[]{System.getProperty("test.data.dir", "test/data")});

    private static final String[] CONFIG_SPECS = {
        "id = 001, first",
        "suppressed = 999t?($t == 1), DeleteRecordIfFieldNotEmpty"
    };

    private Record makeRecord(String id, boolean suppressed)
    {
        MarcFactory marcFactory = MarcFactory.newInstance();
        Record rec = marcFactory.newRecord();
        rec.addVariableField(marcFactory.newControlField("001", id));
        if (suppressed)
        {
            DataField f999 = marcFactory.newDataField("999", ' ', ' ');
            f999.addSubfield(marcFactory.newSubfield('t', "1"));
            rec.addVariableField(f999);
        }
        return rec;
    }

    private MarcReader readerOf(Record... records)
    {
        final Iterator<Record> iter = Arrays.asList(records).iterator();
        return new MarcReader()
        {
            @Override public boolean hasNext() { return iter.hasNext(); }
            @Override public Record next() { return iter.next(); }
        };
    }

    @Test
    public void testDeleteThenAddCancelsDelete() throws Exception
    {
        List<AbstractValueIndexer<?>> valueIndexers = factory.createValueIndexers(CONFIG_SPECS);
        SolrProxy proxy = Mockito.mock(SolrProxy.class);
        Indexer indexer = new Indexer(valueIndexers, proxy);

        MarcReader reader = readerOf(
            makeRecord("rec1", true),   // File 1: delete
            makeRecord("rec2", true),   // File 1: delete (stays deleted)
            makeRecord("rec1", false)   // File 2: re-add
        );

        indexer.indexToSolr(reader);
        indexer.endProcessing();

        assertEquals(Arrays.asList("rec2"), indexer.getPendingDeletes());
        verify(proxy, never()).delete("rec1");
        verify(proxy).delete("rec2");
    }

    @Test
    public void testAddThenDeleteStillDeletes() throws Exception
    {
        List<AbstractValueIndexer<?>> valueIndexers = factory.createValueIndexers(CONFIG_SPECS);
        SolrProxy proxy = Mockito.mock(SolrProxy.class);
        Indexer indexer = new Indexer(valueIndexers, proxy);

        MarcReader reader = readerOf(
            makeRecord("rec1", false),  // File 1: add
            makeRecord("rec1", true)    // File 2: delete
        );

        indexer.indexToSolr(reader);
        indexer.endProcessing();

        assertEquals(Arrays.asList("rec1"), indexer.getPendingDeletes());
        verify(proxy).delete("rec1");
    }

    @Test
    public void testOutOfOrderWorkerCompletionUsesSequenceNumber() throws Exception
    {
        List<AbstractValueIndexer<?>> valueIndexers = factory.createValueIndexers(CONFIG_SPECS);
        SolrProxy proxy = Mockito.mock(SolrProxy.class);
        Indexer indexer = new Indexer(valueIndexers, proxy);

        // Simulate Worker B finishing seq 2 (add) BEFORE Worker A finishes seq 1 (delete)
        indexer.getIndexDoc(makeRecord("rec1", false), 2);
        indexer.getIndexDoc(makeRecord("rec1", true), 1);

        assertTrue(indexer.getPendingDeletes().isEmpty());

        // Simulate Worker B finishing seq 4 (delete) BEFORE Worker A finishes seq 3 (add)
        indexer.getIndexDoc(makeRecord("rec2", true), 4);
        indexer.getIndexDoc(makeRecord("rec2", false), 3);

        assertEquals(Arrays.asList("rec2"), indexer.getPendingDeletes());
    }

    @Test
    public void testThreadedIndexerDeleteThenAdd() throws Exception
    {
        String prevThreads = System.getProperty("solrmarc.indexer.threadcount");
        System.setProperty("solrmarc.indexer.threadcount", "4");
        try
        {
            List<AbstractValueIndexer<?>> valueIndexers = factory.createValueIndexers(CONFIG_SPECS);
            SolrProxy proxy = Mockito.mock(SolrProxy.class);
            when(proxy.addDocs(anyCollection())).thenAnswer(inv -> ((java.util.Collection<?>) inv.getArgument(0)).size());

            ThreadedIndexer indexer = new ThreadedIndexer(valueIndexers, proxy, 64, 16);

            MarcReader reader = readerOf(
                makeRecord("rec1", true),
                makeRecord("rec2", true),
                makeRecord("rec3", false),
                makeRecord("rec1", false),
                makeRecord("rec3", true)
            );

            indexer.indexToSolr(reader);
            indexer.endProcessing();

            verify(proxy, never()).delete("rec1");
            verify(proxy).delete("rec2");
            verify(proxy).delete("rec3");
        }
        finally
        {
            if (prevThreads == null) System.clearProperty("solrmarc.indexer.threadcount");
            else System.setProperty("solrmarc.indexer.threadcount", prevThreads);
        }
    }
}
