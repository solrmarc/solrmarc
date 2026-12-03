package org.solrmarc.solr;

import java.util.Collection;

import org.apache.solr.client.solrj.SolrQuery;
import org.apache.solr.client.solrj.SolrServerException;
import org.apache.solr.client.solrj.response.QueryResponse;
import org.solrmarc.driver.RecordAndDoc;

public abstract class SolrProxy
{
    /**
     * return true if exception is a SolrException
     *
     * @param e  exception to check
     * @return   true if exception is a SolrException
     */
    public final boolean isSolrException(Exception e)
    {
        if (e.getCause() instanceof SolrServerException)
            return(true);
        return false;
    }

    /**
     * given a SolrInputDocument add it to the index
     * 
     * @param document  document to add to Solr index
     * @return          a string representation of the document
     */

    public abstract int addDoc(RecordAndDoc document);

    public abstract int addDocs(Collection<RecordAndDoc> docQ);

    /**
     * delete doc from the index
     * 
     * @param id
     *            the unique identifier of the document to be deleted
     */
    public abstract void delete(String id);

    /**
     * commit changes to the index
     *
     * @param optimize  Solr run database post-commit
     */
    public abstract void commit(boolean optimize);

    public abstract QueryResponse query(SolrQuery params);

    /**
     * Release any resources held by this proxy, such as the thread pools of an
     * underlying solrj client. Called once indexing (including the final commit)
     * is finished. Implementations must tolerate being called more than once.
     * The default implementation has nothing to release.
     */
    public void close()
    {
    }

    /**
     * Reflectively invoke a no-argument method (such as close() or shutdown()) on a
     * dynamically loaded solrj client, if it has one. A missing method is ignored,
     * and any failure is reported as a SolrRuntimeException.
     *
     * @param client      the solrj client object
     * @param methodName  the name of the public no-argument method to invoke
     * @return true if the method existed and was invoked
     */
    protected static boolean invokeIfPresent(Object client, String methodName)
    {
        java.lang.reflect.Method method;
        try
        {
            method = client.getClass().getMethod(methodName);
        }
        catch (NoSuchMethodException e)
        {
            return false;
        }
        try
        {
            method.invoke(client);
            return true;
        }
        catch (Exception e)
        {
            Throwable cause = (e instanceof java.lang.reflect.InvocationTargetException) ? e.getCause() : e;
            throw new SolrRuntimeException("Error calling " + methodName + "() on solrj client " + client.getClass().getName(), cause);
        }
    }
}