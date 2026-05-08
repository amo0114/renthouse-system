import { defineAsyncComponent } from "vue";
import { showToast } from "vant";

const LAST_RUNTIME_ERROR_KEY = "rent_house:last_runtime_error";
const ROUTE_RETRY_PREFIX = "rent_house:route_chunk_retry:";

const ASYNC_CHUNK_ERROR_PATTERNS = [
  /Failed to fetch dynamically imported module/i,
  /Importing a module script failed/i,
  /error loading dynamically imported module/i,
  /ChunkLoadError/i,
  /Loading CSS chunk/i,
  /Unable to preload CSS/i,
];

const EmptyAsyncFallback = {
  name: "EmptyAsyncFallback",
  render() {
    return null;
  },
};

function getErrorMessage(error) {
  if (typeof error === "string") {
    return error;
  }

  if (error instanceof Error) {
    return error.message || error.toString();
  }

  if (typeof error?.message === "string") {
    return error.message;
  }

  return String(error ?? "");
}

function getCurrentPath() {
  if (typeof window === "undefined") {
    return "/";
  }

  return `${window.location.pathname}${window.location.search}${window.location.hash}`;
}

function getRetryKey(path) {
  return `${ROUTE_RETRY_PREFIX}${path}`;
}

function safeSessionStorageSet(key, value) {
  try {
    sessionStorage.setItem(key, value);
  } catch (error) {
    console.warn("sessionStorage set failed:", error);
  }
}

function safeSessionStorageGet(key) {
  try {
    return sessionStorage.getItem(key);
  } catch (error) {
    console.warn("sessionStorage get failed:", error);
    return null;
  }
}

function safeSessionStorageRemove(key) {
  try {
    sessionStorage.removeItem(key);
  } catch (error) {
    console.warn("sessionStorage remove failed:", error);
  }
}

function persistRuntimeError(error, extra = {}) {
  if (typeof window === "undefined") {
    return;
  }

  const payload = {
    at: new Date().toISOString(),
    href: window.location.href,
    message: getErrorMessage(error),
    stack: error?.stack || "",
    userAgent: navigator.userAgent,
    ...extra,
  };

  window.__H5_LAST_RUNTIME_ERROR__ = payload;
  safeSessionStorageSet(LAST_RUNTIME_ERROR_KEY, JSON.stringify(payload));
}

export function isAsyncChunkLoadError(error) {
  const message = getErrorMessage(error);
  return ASYNC_CHUNK_ERROR_PATTERNS.some((pattern) => pattern.test(message));
}

function tryRecoverRouteChunk(path) {
  if (typeof window === "undefined" || !path) {
    return false;
  }

  const retryKey = getRetryKey(path);
  if (safeSessionStorageGet(retryKey) === "1") {
    return false;
  }

  safeSessionStorageSet(retryKey, "1");
  showToast("页面资源已更新，正在重新加载");
  window.location.replace(path);
  return true;
}

export function createRecoverableAsyncComponent(loader, options = {}) {
  const {
    componentName = "AnonymousAsyncComponent",
    errorComponent = EmptyAsyncFallback,
    onPermanentError,
  } = options;

  return defineAsyncComponent({
    loader,
    delay: 120,
    suspensible: false,
    errorComponent,
    onError(error, retry, fail, attempts) {
      persistRuntimeError(error, {
        kind: "async-component",
        componentName,
        attempts,
      });

      if (isAsyncChunkLoadError(error) && attempts < 2) {
        retry();
        return;
      }

      if (typeof onPermanentError === "function") {
        onPermanentError(error);
      }

      fail(error);
    },
  });
}

export function installRuntimeRecovery(app, router) {
  router.afterEach((to) => {
    safeSessionStorageRemove(getRetryKey(to.fullPath));
  });

  router.onError((error, to) => {
    const targetPath = to?.fullPath || getCurrentPath();
    persistRuntimeError(error, {
      kind: "router",
      targetPath,
    });

    console.error("Route load error:", error);

    if (isAsyncChunkLoadError(error)) {
      if (tryRecoverRouteChunk(targetPath)) {
        return;
      }
      showToast("页面资源加载失败，请手动刷新重试");
      return;
    }

    showToast("页面加载异常，请稍后重试");
  });

  app.config.errorHandler = (error, instance, info) => {
    persistRuntimeError(error, {
      kind: "vue",
      info,
      componentName: instance?.type?.name || "AnonymousComponent",
    });

    console.error("Vue runtime error:", info, error);
  };

  window.addEventListener("unhandledrejection", (event) => {
    persistRuntimeError(event.reason, {
      kind: "unhandledrejection",
      targetPath: getCurrentPath(),
    });

    if (!isAsyncChunkLoadError(event.reason)) {
      return;
    }

    event.preventDefault();

    if (tryRecoverRouteChunk(getCurrentPath())) {
      return;
    }

    showToast("页面资源加载失败，请手动刷新重试");
  });

  window.addEventListener("error", (event) => {
    const error = event.error || event.message;
    if (!isAsyncChunkLoadError(error)) {
      return;
    }

    persistRuntimeError(error, {
      kind: "window-error",
      targetPath: getCurrentPath(),
    });

    event.preventDefault?.();

    if (tryRecoverRouteChunk(getCurrentPath())) {
      return;
    }

    showToast("页面脚本加载失败，请手动刷新重试");
  });
}
