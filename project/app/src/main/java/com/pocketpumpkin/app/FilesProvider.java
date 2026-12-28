package com.pocketpumpkin.app;

import android.database.Cursor;
import android.database.MatrixCursor;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import android.provider.DocumentsProvider;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;

/** Shows every Pocket Pumpkin server profile folder in the phone's Files app. */
public class FilesProvider extends DocumentsProvider {
    static final String AUTHORITY = "com.pocketpumpkin.app.files";
    static final String ROOT = "server";

    private static final String[] ROOT_COLUMNS = {
        Root.COLUMN_ROOT_ID, Root.COLUMN_DOCUMENT_ID, Root.COLUMN_TITLE,
        Root.COLUMN_FLAGS, Root.COLUMN_ICON};
    private static final String[] DOC_COLUMNS = {
        Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
        Document.COLUMN_FLAGS, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED};

    @Override public boolean onCreate() { return true; }

    private String rootFor(String docId) {
        int slash = docId.indexOf('/');
        return slash < 0 ? docId : docId.substring(0, slash);
    }

    private File baseForRoot(String rootId) {
        if (ROOT.equals(rootId) || Profiles.DEFAULT_ID.equals(rootId)) {
            File dir = new File(getContext().getFilesDir(), "server");
            dir.mkdirs();
            return dir;
        }
        return Profiles.dirFor(getContext(), rootId);
    }

    private String titleForRoot(String rootId) {
        List<Profiles.Profile> profiles = Profiles.list(getContext());
        if (ROOT.equals(rootId)) {
            return "Pocket Pumpkin (" + profiles.get(0).name + ")";
        }
        for (Profiles.Profile p : profiles) {
            if (p.id.equals(rootId)) return "Pocket Pumpkin — " + p.name;
        }
        return "Pocket Pumpkin";
    }

    /** Turns a document ID into a File, refusing any path outside that profile's folder. */
    private File file(String docId) throws FileNotFoundException {
        try {
            String rootId = rootFor(docId);
            File base = baseForRoot(rootId);
            String top = base.getCanonicalPath();
            int slash = docId.indexOf('/');
            File f = slash < 0 ? base : new File(base, docId.substring(slash + 1));
            String path = f.getCanonicalPath();
            if (!path.equals(top) && !path.startsWith(top + File.separator)) {
                throw new FileNotFoundException(docId);
            }
            return f;
        } catch (IOException e) {
            throw new FileNotFoundException(docId);
        }
    }

    private String id(String rootId, File f) {
        File base = baseForRoot(rootId);
        if (f.equals(base)) return rootId;
        return rootId + "/" + f.getPath().substring(base.getPath().length() + 1);
    }

    private void add(MatrixCursor cursor, String rootId, File f) {
        File base = baseForRoot(rootId);
        boolean folder = f.isDirectory();
        String name = f.equals(base) ? titleForRoot(rootId) : f.getName();
        int flags = folder ? Document.FLAG_DIR_SUPPORTS_CREATE : Document.FLAG_SUPPORTS_WRITE;
        if (!f.equals(base)) {
            flags |= Document.FLAG_SUPPORTS_DELETE | Document.FLAG_SUPPORTS_RENAME;
        }
        String type = Document.MIME_TYPE_DIR;
        if (!folder) {
            int dot = name.lastIndexOf('.');
            String ext = dot >= 0 ? name.substring(dot + 1).toLowerCase() : "";
            type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
            if (ext.equals("toml") || ext.equals("log") || ext.equals("json")) type = "text/plain";
            if (type == null) type = "application/octet-stream";
        }
        cursor.newRow()
            .add(Document.COLUMN_DOCUMENT_ID, id(rootId, f))
            .add(Document.COLUMN_DISPLAY_NAME, name)
            .add(Document.COLUMN_MIME_TYPE, type)
            .add(Document.COLUMN_FLAGS, flags)
            .add(Document.COLUMN_SIZE, f.length())
            .add(Document.COLUMN_LAST_MODIFIED, f.lastModified());
    }

    @Override public Cursor queryRoots(String[] projection) {
        MatrixCursor c = new MatrixCursor(ROOT_COLUMNS);
        List<Profiles.Profile> profiles = Profiles.list(getContext());
        for (Profiles.Profile p : profiles) {
            String rootId = Profiles.DEFAULT_ID.equals(p.id) ? ROOT : p.id;
            c.newRow()
                .add(Root.COLUMN_ROOT_ID, rootId)
                .add(Root.COLUMN_DOCUMENT_ID, rootId)
                .add(Root.COLUMN_TITLE, titleForRoot(rootId))
                .add(Root.COLUMN_FLAGS, Root.FLAG_SUPPORTS_CREATE | Root.FLAG_SUPPORTS_IS_CHILD)
                .add(Root.COLUMN_ICON, android.R.drawable.ic_media_play);
        }
        return c;
    }

    @Override public Cursor queryDocument(String documentId, String[] projection)
            throws FileNotFoundException {
        String rootId = rootFor(documentId);
        File f = file(documentId);
        if (!f.exists()) throw new FileNotFoundException(documentId);
        MatrixCursor c = new MatrixCursor(DOC_COLUMNS);
        add(c, rootId, f);
        return c;
    }

    @Override public Cursor queryChildDocuments(String parentId, String[] projection, String sort)
            throws FileNotFoundException {
        String rootId = rootFor(parentId);
        boolean isRoot = parentId.equals(rootId);
        MatrixCursor c = new MatrixCursor(DOC_COLUMNS);
        File[] children = file(parentId).listFiles();
        if (children != null) {
            for (File child : children) {
                // Keep the Pumpkin binary hidden so it cannot be broken by accident.
                if (isRoot && child.getName().startsWith("pumpkin")
                        && !child.getName().endsWith(".toml")) continue;
                add(c, rootId, child);
            }
        }
        return c;
    }

    @Override public boolean isChildDocument(String parentId, String documentId) {
        return documentId.startsWith(parentId + "/");
    }

    @Override public ParcelFileDescriptor openDocument(String documentId, String mode,
            CancellationSignal signal) throws FileNotFoundException {
        return ParcelFileDescriptor.open(file(documentId), ParcelFileDescriptor.parseMode(mode));
    }

    @Override public String createDocument(String parentId, String type, String name)
            throws FileNotFoundException {
        String rootId = rootFor(parentId);
        String clean = name.replace('/', '_');
        File target = file(parentId + "/" + clean);
        for (int i = 1; target.exists(); i++) {
            target = file(parentId + "/" + i + "-" + clean);
        }
        try {
            boolean made = Document.MIME_TYPE_DIR.equals(type)
                ? target.mkdir() : target.createNewFile();
            if (!made) throw new FileNotFoundException("Could not create " + name);
        } catch (IOException e) {
            throw new FileNotFoundException("Could not create " + name);
        }
        return id(rootId, target);
    }

    @Override public void deleteDocument(String documentId) throws FileNotFoundException {
        if (documentId.equals(rootFor(documentId))) throw new FileNotFoundException("Cannot delete this folder");
        delete(file(documentId));
    }

    private void delete(File f) throws FileNotFoundException {
        File[] children = f.listFiles();
        if (children != null) for (File child : children) delete(child);
        if (!f.delete()) throw new FileNotFoundException("Could not delete " + f.getName());
    }

    @Override public String renameDocument(String documentId, String name)
            throws FileNotFoundException {
        String rootId = rootFor(documentId);
        if (documentId.equals(rootId)) throw new FileNotFoundException("Cannot rename this folder");
        File from = file(documentId);
        String clean = name.replace('/', '_');
        File to = file(id(rootId, from.getParentFile()) + "/" + clean);
        if (to.exists() || !from.renameTo(to)) throw new FileNotFoundException("Could not rename");
        return id(rootId, to);
    }
}
