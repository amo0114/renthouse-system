import request from "@/utils/request";

export function getAiUsagePage(params) {
  return request({
    url: "/admin/ai/usage/page",
    method: "get",
    params,
  });
}

export function getAiModerationPage(params) {
  return request({
    url: "/admin/ai/moderation/page",
    method: "get",
    params,
  });
}
