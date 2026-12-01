package org.solrmarc.driver;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.solrmarc.index.indexer.IndexerSpecException;
import org.solrmarc.solr.SolrRuntimeException;

import joptsimple.OptionException;
import joptsimple.OptionParser;
import joptsimple.OptionSet;
import joptsimple.OptionSpec;

/**
 * This class is the common parent for top level executable programs included as a part of SolrMarc,
 * most notably IndexDriver, and SolrMarcDebug.  Its purpose is to handle command-line arguments
 * that are passed to any of those programs.  It relies on the external library joptsimple.
 * https://pholser.github.io/jopt-simple/
 *
 * @author rh9ec
 *
 */

public class BootableMain
{
    private static final LoggerDelegator logger = new LoggerDelegator(BootableMain.class);

    protected String[] homeDirStrs;
    protected String[] addnlLibDirStrs;
    protected OptionSpec<String> readOpts;
    protected OptionSpec<String> configSpecs;
    protected OptionSpec<String> homeDirs;
    protected OptionSpec<String> addnlLibDirs;
    protected OptionSpec<File> solrjDir;
    protected OptionSpec<String> solrjClass;
    protected OptionSpec<String> solrUser;
    protected OptionSpec<String> solrPassword;
    protected OptionSpec<File> solrPasswordFile;
    protected OptionSpec<File> deleteRecordByIdFile;
    protected OptionSpec<File> errorMarcErrOutFile;
    protected OptionSpec<File> errorIndexErrOutFile;
    protected OptionSpec<File> errorSolrErrOutFile;
    protected OptionSpec<String> files;
    protected OptionSet options = null;

    /**
     * Extract command line arguments and store them in various protected variables.
     *
     * @param args - the command line arguments passed to the Boot class, except for the first one
     *                which specifies which main program is to be executed.
     *
     * @param failOnZeroArgs - true will cause the program to exit and print a help message
     *                detailing the valid command-line arguments.  false will simply do nothing
     *                and return.
     */
    protected void processArgs(String[] args, boolean failOnZeroArgs)
    {
        OptionParser parser = new OptionParser(  );
        readOpts = parser.acceptsAll(Arrays.asList( "r", "reader_opts"), "file containing MARC Reader options").withRequiredArg().defaultsTo("marcreader.properties");
        configSpecs = parser.acceptsAll(Arrays.asList( "c", "config"), "index specification file to use").withRequiredArg();
        homeDirs = parser.accepts("dir", "directory to look in for scripts, mixins, and translation maps").withRequiredArg().ofType( String.class );
        addnlLibDirs = parser.accepts("lib_local", "directory to look in for additional jars and libraries").withRequiredArg().defaultsTo("lib_local");
        solrjDir = parser.accepts("solrj", "directory to look in for jars required for SolrJ").withRequiredArg().ofType( File.class );
        solrjClass = parser.accepts("solrjClassName", "Classname of class to use for talking to solr").withRequiredArg();
        solrUser = parser.accepts("solrUser", "Username for Solr basic authentication, if the Solr instance requires it").withRequiredArg();
        solrPassword = parser.accepts("solrPassword", "Password for Solr basic authentication, if the Solr instance requires it. Not recommended on shared systems, since it is visible in shell history and process listings - prefer -solrPasswordFile instead.").withRequiredArg();
        solrPasswordFile = parser.accepts("solrPasswordFile", "File containing the password for Solr basic authentication, as an alternative to -solrPassword that avoids exposing the password in shell history or process listings. Mutually exclusive with -solrPassword.").withRequiredArg().ofType( File.class );
        errorMarcErrOutFile = parser.accepts("marcerr", "File to write records with errors.(not yet implemented)").withRequiredArg().ofType( File.class );
        errorIndexErrOutFile = parser.accepts("indexerr", "File to write the solr documents for records with errors.(not yet implemented)").withRequiredArg().ofType( File.class );
        errorSolrErrOutFile = parser.accepts("solrerr", "File to write the solr documents for records with errors.(not yet implemented)").withRequiredArg().ofType( File.class );
        deleteRecordByIdFile = parser.accepts("del", "File to read list of document ids that are to be deleted").withRequiredArg().ofType( File.class );
        parser.accepts("debug", "non-multithreaded debug mode");
        parser.acceptsAll(Arrays.asList( "solrURL", "url", "u"), "URL of Remote Solr to use, or stdout to print records, or devnull to discard them").withRequiredArg();
        parser.acceptsAll(Arrays.asList( "solrCommit"), "Whether to commit, true or false").withRequiredArg();
      //  parser.acceptsAll(Arrays.asList("print", "stdout"), "write output to stdout in user readable format").availableUnless("solrURL");
     //   parser.acceptsAll(Arrays.asList("null"), "discard all output, and merely show errors and warnings").availableUnless("solrURL");
        parser.acceptsAll(Arrays.asList("?", "help"), "show this usage information").forHelp();
        //parser.mutuallyExclusive("stdout", "solrURL");
        processAddnlArgs(parser);
        files = parser.nonOptions().ofType( String.class );

        options = null;
        try {
            options = parser.parse(args );
        }
        catch (OptionException uoe)
        {
            try
            {
                System.err.println(uoe.getMessage());
                parser.printHelpOn(System.err);
            }
            catch (IOException e)
            {
            }
            System.exit(1);
        }
        if ((failOnZeroArgs && args.length == 0) || options.has("help"))
        {
            try
            {
                parser.printHelpOn(System.err);
            }
            catch (IOException e)
            {
            }
            System.exit(0);
        }
        if (options.has("dir"))
        {
            File defDir = new File(Boot.getDefaultHomeDir());
            List<String> homeDirList = new ArrayList<>();
            boolean hasDefDir = false;
            for (String dir :  (options.valueOf(homeDirs).replaceAll("[,;]", "|").split("[|]")))
            {
                File dirAsFile = new File(dir);
                if (dirAsFile.getAbsolutePath().equals(defDir.getAbsolutePath()))
                {
                    hasDefDir = true;
                }
                if (!homeDirList.contains(dirAsFile.getAbsolutePath())) {
                    homeDirList.add(dirAsFile.getAbsolutePath());
                    logger.debug("Adding directory: " + dirAsFile.getAbsolutePath());
                }
            }
            if (!hasDefDir)
            {
                homeDirList.add(defDir.getAbsolutePath());
            }
            this.homeDirStrs = ((String[]) homeDirList.toArray(new String[0]));
        }
        else
        {
            homeDirStrs = new String[]{ Boot.getDefaultHomeDir() };
        }
        System.setProperty("solrmarc.home.dir", homeDirStrs[0]);

        LoggerDelegator.reInit(this.homeDirStrs);
        if (needsSolrJ())
        {
            if (!hasSolrJ())
            {
                File solrJPath = (options.has(this.solrjDir) ? (File) this.options.valueOf(this.solrjDir) : new File("lib-solrj"));
                try
                {
                    if (solrJPath.isAbsolute())
                    {
                        Boot.extendClasspathWithSolJJarDir(null, solrJPath);
                    }
                    else
                    {
                        Boot.extendClasspathWithSolJJarDir(this.homeDirStrs, solrJPath);
                    }
                }
                catch (IndexerSpecException ise)
                {
                    logger.fatal("Fatal error: Failure to load SolrJ", ise);
                    logger.error("Exiting...");
                    System.exit(10);
                }
            }
        }
        // Now add local lib directories
        try {
            if (addnlLibDirs.value(options) != null)
            {
                addnlLibDirStrs = addnlLibDirs.value(options).split("[,;|]");
                Boot.extendClasspathWithLocalJarDirs(homeDirStrs, addnlLibDirStrs);
            }
        }
        catch (IndexerSpecException ise)
        {
            logger.fatal("Fatal error: Failure to load SolrJ", ise);
            logger.error("Exiting...");
            System.exit(10);
        }
    }

    protected void processAddnlArgs(OptionParser parser)
    {
        // TODO Auto-generated method stub
        
    }

    /**
     * Resolves the actual Solr basic-auth password to use, given the parsed
     * command-line options. Pulled out of IndexDriver.configureOutput() into
     * a standalone method specifically so it can be unit tested in complete
     * isolation, without needing a real (or even fake) Solr connection at
     * all - this only deals with option/file resolution, never touches the
     * network.
     *
     * @param options           the parsed OptionSet
     * @param solrPassword      the -solrPassword OptionSpec
     * @param solrPasswordFile  the -solrPasswordFile OptionSpec
     * @return the resolved password, or null if neither option was supplied
     * @throws SolrRuntimeException if both options were supplied, if the
     *         password file doesn't exist, or if it can't be read
     */
    protected static String resolveSolrPassword(OptionSet options, OptionSpec<String> solrPassword, OptionSpec<File> solrPasswordFile)
    {
        String solrUserPassword = solrPassword.value(options);
        if (options.has(solrPasswordFile))
        {
            if (solrUserPassword != null)
            {
                throw new SolrRuntimeException("Specify either -solrPassword or -solrPasswordFile, not both");
            }
            File passwordFile = options.valueOf(solrPasswordFile);
            try (BufferedReader reader = new BufferedReader(new FileReader(passwordFile)))
            {
                solrUserPassword = reader.readLine();
            }
            catch (FileNotFoundException e)
            {
                throw new SolrRuntimeException("Solr password file not found: " + passwordFile.getAbsolutePath(), e);
            }
            catch (IOException e)
            {
                throw new SolrRuntimeException("Error reading Solr password file: " + passwordFile.getAbsolutePath(), e);
            }
            if (solrUserPassword != null)
            {
                // trim trailing newline/whitespace - common when the file was
                // created with an editor or `echo` that appends one
                solrUserPassword = solrUserPassword.trim();
            }
        }
        return solrUserPassword;
    }

    private boolean hasSolrJ()
    {
        try {
            Boot.classForName("org.apache.solr.common.SolrInputDocument");
        }
        catch (ClassNotFoundException e)
        {
            return false;
        }
        return true;
    }

    protected boolean needsSolrJ()
    {
        return true;
    }
}