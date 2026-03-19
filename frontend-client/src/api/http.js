export class HttpError extends Error {
  constructor(message, status, payload) {
    super(message);
    this.name = "HttpError";
    this.status = status;
    this.payload = payload;
  }
}

export async function request(url, options = {}) {
  const init = {
    ...options,
    credentials: "include",
    headers: { ...(options.headers || {}) }
  };

  if (options.body !== undefined) {
    init.body = JSON.stringify(options.body);
    init.headers["Content-Type"] = "application/json";
  }

  const response = await fetch(url, init);
  const result = await response.json().catch(() => ({}));

  if (!response.ok || result.success === false) {
    throw new HttpError(result.message || "请求失败", response.status, result);
  }

  return result.data;
}
