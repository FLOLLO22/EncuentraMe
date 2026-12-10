import { useEffect, useState } from 'react';
import { fetchBlob } from '../api/client';

/** Muestra una imagen protegida: se descarga con el token y se presenta como URL local temporal. */
export default function AuthImage({ imageId, alt, className }) {
  const [url, setUrl] = useState(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let objectUrl;
    let cancelled = false;
    fetchBlob(`/images/${imageId}`)
      .then((b) => {
        if (cancelled) return;
        objectUrl = URL.createObjectURL(b);
        setUrl(objectUrl);
      })
      .catch(() => !cancelled && setFailed(true));
    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [imageId]);

  if (failed) return <div className={`post-cover-empty ${className || ''}`} role="img" aria-label="Imagen no disponible"><i className="bi bi-image-alt" aria-hidden="true" /></div>;
  if (!url) return <div className={`post-cover-empty placeholder-glow ${className || ''}`} aria-busy="true"><span className="placeholder col-12 h-100" /></div>;
  return <img src={url} alt={alt} className={className} />;
}
