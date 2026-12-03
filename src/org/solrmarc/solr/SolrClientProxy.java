package org.solrmarc.solr;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.apache.solr.client.solrj.SolrQuery;
import org.apache.solr.client.solrj.response.QueryResponse;
import org.apache.solr.client.solrj.response.UpdateResponse;
import org.apache.solr.common.SolrException;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.params.SolrParams;
import org.apache.solr.common.util.NamedList;
import org.solrmarc.driver.RecordAndDoc;

public class SolrClientProxy extends SolrProxy
{
    Object solrclient;
    Method addDoc;
    Method addDocs;
    Method commit;
    Method optimize;
    Method delete;
    Method query;

    private boolean closed = false;

    /**
     * Closes the solrj client (SolrClient implements Closeable), shutting down its
     * thread pools. This matters for clients such as Solr 10.1's HttpJdkSolrClient,
     * whose request-body executor uses non-daemon threads that would otherwise keep
     * the JVM alive for 60 seconds after indexing has finished.
     */
    @Override
    public synchronized void close()
    {
        if (closed) return;
        closed = true;
        invokeIfPresent(solrclient, "close");
    }

    public SolrClientProxy(Object httpsolrclient)
    {
        this.solrclient = httpsolrclient;
        try
        {
            this.addDoc = getMethod(solrclient, "add", org.apache.solr.common.SolrInputDocument.class);
            this.addDocs = getMethod(solrclient, "add", Collection.class );
            this.commit = getMethod(solrclient, "commit");
            this.optimize = getMethod(solrclient, "optimize");
            this.delete = getMethod(solrclient, "deleteById", String.class);
            this.query = getMethod(solrclient, "query", SolrParams.class);
        }
        catch (NoSuchMethodException | SecurityException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
            //throw new IndexerSpecException(e, eErrorSeverity.FATAL, "Unable to find needed methods in solrj jars.")
        }
    }

    private static Method getMethod(Object solrclient, String methodName, Class<?> ... parmClasses) throws NoSuchMethodException, SecurityException
    {
        Class<?> theClazz = solrclient.getClass();
        Method result = null;
        do { 
            try { 
                result = theClazz.getDeclaredMethod(methodName, parmClasses);
            }
            catch (NoSuchMethodException e)
            {
                if (theClazz == Object.class)
                {
                    throw e;
                }
                theClazz = theClazz.getSuperclass();
            }            
        } while (result == null);
        return result;
    }

    public int addDoc(RecordAndDoc recDoc)
    {
        int num = 0;
        try
        {
            SolrInputDocument inputDoc = recDoc.getDoc();
        	UpdateResponse resp = (UpdateResponse) addDoc.invoke(solrclient, inputDoc);
            @SuppressWarnings("unused")
            int status = resp.getStatus();
            return(++num);
        }
        catch (SolrException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
        catch (IllegalAccessException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
        catch (IllegalArgumentException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
        catch (InvocationTargetException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
    }

    @Override
    public int addDocs(Collection<RecordAndDoc> recdocQ)
    {
        int num = 0;
        try
        {
        	List<SolrInputDocument> docQ = new ArrayList<SolrInputDocument>(recdocQ.size());
        	for (RecordAndDoc recdoc : recdocQ)
        	{
        		docQ.add(recdoc.getDoc());
        	}
        	UpdateResponse resp = (UpdateResponse) addDocs.invoke(solrclient, docQ);
            NamedList<Object> respresp = resp.getResponse();
            @SuppressWarnings("unused")
            int size = respresp.size();
            num += docQ.size();
            return(num);
        }
        catch (SolrException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
        catch (IllegalAccessException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
        catch (IllegalArgumentException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
        catch (InvocationTargetException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
    }

    @Override
    public void commit(boolean doOptimize)
    {
        try
        {
            if (doOptimize)
                optimize.invoke(solrclient);
            else
                commit.invoke(solrclient);
        }
        catch (IllegalAccessException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
        catch (IllegalArgumentException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
        catch (InvocationTargetException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
    }

    @Override
    public void delete(String id)
    {
        try
        {
            delete.invoke(solrclient, id);
        }
        catch (IllegalAccessException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
        catch (IllegalArgumentException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
        catch (InvocationTargetException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
    }

    @Override
    public QueryResponse query(SolrQuery params)
    {
        QueryResponse result = null;
        try
        {
            result = (QueryResponse)query.invoke(solrclient, params);
        }
        catch (IllegalAccessException | IllegalArgumentException | InvocationTargetException e)
        {
            throw(new SolrRuntimeException("SolrserverException", e));
        }
        return result;
    }

}
