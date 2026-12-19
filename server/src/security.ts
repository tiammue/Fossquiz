import type { NextFunction, Request, Response } from 'express';

export function securityHeaders(_req: Request, res: Response, next: NextFunction): void {
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('X-Frame-Options', 'DENY');
  res.setHeader('Referrer-Policy', 'no-referrer');
  res.setHeader('Permissions-Policy', 'camera=(), microphone=(), geolocation=()');
  next();
}

export function createRateLimiter(opts: { windowMs: number; maxAttempts: number }) {
  const hits = new Map<string, number[]>();

  return (req: Request, res: Response, next: NextFunction): void => {
    const ip =
      (typeof req.headers['x-forwarded-for'] === 'string'
        ? req.headers['x-forwarded-for'].split(',')[0].trim()
        : null) ||
      req.ip ||
      req.socket.remoteAddress ||
      'unknown';

    const now = Date.now();
    const cutoff = now - opts.windowMs;
    const recent = (hits.get(ip) ?? []).filter((ts) => ts > cutoff);

    if (recent.length >= opts.maxAttempts) {
      const retryAfterSec = Math.max(1, Math.ceil((recent[0] + opts.windowMs - now) / 1000));
      res.setHeader('Retry-After', String(retryAfterSec));
      res.status(429).json({
        error: `Too many authentication attempts. Try again in ${retryAfterSec}s.`,
      });
      return;
    }

    recent.push(now);
    hits.set(ip, recent);
    // Keep map bounded
    if (hits.size > 500) {
      for (const [k, arr] of hits.entries()) {
        if (arr.every((ts) => ts <= cutoff)) hits.delete(k);
      }
    }
    next();
  };
}
