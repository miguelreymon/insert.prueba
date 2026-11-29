'use strict';

const SUPABASE_KEY = process.env.SUPABASE_KEY || 'sb_publishable_sDt_KaaLFQwIRcGOTqjHiA_3WIxRQV3';

function isSafeExternalUrl(rawUrl) {
  let u;
  try {
    u = new URL(rawUrl);
  } catch {
    return false;
  }
  if (u.protocol !== 'http:' && u.protocol !== 'https:') return false;
  const host = u.hostname.toLowerCase();
  if (
    host === 'localhost' ||
    host === '0.0.0.0' ||
    host === '::1' ||
    host.endsWith('.local') ||
    /^127\./.test(host) ||
    /^10\./.test(host) ||
    /^192\.168\./.test(host) ||
    /^169\.254\./.test(host) ||
    /^172\.(1[6-9]|2\d|3[01])\./.test(host)
  ) {
    return false;
  }
  return true;
}

function buildHeaders(targetUrl) {
  const headers = {
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36',
    Accept: '*/*'
  };
  const low = targetUrl.toLowerCase();
  if (low.includes('romsgames.net')) {
    headers.Referer = 'https://www.romsgames.net/';
    headers.Origin = 'https://www.romsgames.net';
  } else if (low.includes('supabase.co') && !low.includes('/storage/v1/object/public/')) {
    headers.apikey = SUPABASE_KEY;
    headers.Authorization = `Bearer ${SUPABASE_KEY}`;
  }
  return headers;
}

module.exports = async function handler(req, res) {
  const targetUrl = typeof req.query?.url === 'string' ? req.query.url.trim() : '';
  if (!targetUrl || !isSafeExternalUrl(targetUrl)) {
    return res.status(400).json({ error: 'URL de ROM inválida' });
  }

  const isHead = req.method === 'HEAD';

  try {
    let upstream = await fetch(targetUrl, {
      method: isHead ? 'HEAD' : 'GET',
      headers: buildHeaders(targetUrl),
      redirect: 'follow',
      signal: AbortSignal.timeout(25000)
    });

    if (isHead && upstream.status === 405) {
      upstream = await fetch(targetUrl, {
        method: 'GET',
        headers: { ...buildHeaders(targetUrl), Range: 'bytes=0-127' },
        redirect: 'follow',
        signal: AbortSignal.timeout(15000)
      });
    }

    if (!upstream.ok) {
      return res.status(upstream.status).json({ error: `Origen devolvió HTTP ${upstream.status}` });
    }

    const ct = (upstream.headers.get('content-type') || '').toLowerCase();
    if (ct.includes('text/html')) {
      return res.status(502).json({ error: 'El servidor origen devolvió HTML en lugar de una ROM.' });
    }

    if (isHead) {
      const cl = Number(upstream.headers.get('content-length') || 0);
      try { await upstream.body?.cancel(); } catch (_e) {}
      if (cl > 4.4 * 1024 * 1024) {
        return res.status(413).json({
          error: `La ROM pesa ${(cl / (1024 * 1024)).toFixed(2)} MB y supera el límite de 4.5 MB del proxy Vercel.`
        });
      }
      res.setHeader('Content-Type', 'application/octet-stream');
      return res.status(200).end();
    }

    const arrayBuf = await upstream.arrayBuffer();
    const buf = Buffer.from(arrayBuf);
    if (buf.length < 128) {
      return res.status(502).json({ error: 'El archivo ROM recibido está vacío o dañado.' });
    }

    // Vercel serverless response payload limit (~4.5 MB)
    if (buf.length > 4.4 * 1024 * 1024) {
      return res.status(413).json({
        error: `La ROM pesa ${(buf.length / (1024 * 1024)).toFixed(2)} MB y supera el límite de 4.5 MB del proxy Vercel. Habilita CORS en el bucket de Supabase para cargarla directo.`
      });
    }

    const urlPath = new URL(targetUrl).pathname;
    const filename = decodeURIComponent(urlPath.split('/').pop() || 'rom.bin').replace(/["\r\n]/g, '');

    res.setHeader('Content-Type', 'application/octet-stream');
    res.setHeader('Content-Disposition', `inline; filename="${filename}"`);
    res.setHeader('Cache-Control', 'public, max-age=86400, s-maxage=86400');
    return res.status(200).send(buf);
  } catch (err) {
    return res.status(502).json({ error: err?.message || 'No se pudo descargar la ROM desde el proxy.' });
  }
};
