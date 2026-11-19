import { useEffect, useRef, useState } from 'react';
import { BrowserQRCodeReader } from '@zxing/browser';
import { CircleAlert } from 'lucide-react';

/**
 * Live camera QR scanner (ZXing). Calls onResult once with the decoded text, then stops the
 * camera. Browsers only allow the camera on https:// or http://localhost.
 */
export default function QrScanner({ onResult }) {
  const video = useRef(null);
  const [problem, setProblem] = useState(null);

  useEffect(() => {
    let controls;
    let stopped = false;
    const reader = new BrowserQRCodeReader();
    reader
      .decodeFromConstraints({ video: { facingMode: 'environment' } }, video.current, (result, _error, ctrl) => {
        if (result && !stopped) {
          stopped = true;
          ctrl.stop();
          onResult(result.getText());
        }
      })
      .then((c) => {
        controls = c;
        if (stopped) c.stop();
      })
      .catch(() => setProblem('The camera is not available. Allow camera access, or type the code or upload a photo instead.'));
    return () => {
      stopped = true;
      controls?.stop();
    };
  }, [onResult]);

  if (problem) return <div className="banner warning"><CircleAlert size={18} /> {problem}</div>;
  return (
    <div className="scanner">
      <video ref={video} muted playsInline />
      <p className="faint" style={{ textAlign: 'center', marginTop: 8 }}>Point the camera at the QR code on the other student&apos;s phone.</p>
    </div>
  );
}
