package utez.edu.mx.encuentrame.storage;

/** Abstracción de almacenamiento de archivos (local en la v1; sustituible por S3 sin tocar los módulos). */
public interface StorageService {
    String save(byte[] content, String extension);

    byte[] load(String key);

    void delete(String key);
}
