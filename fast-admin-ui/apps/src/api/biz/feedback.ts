import { requestClient } from '#/api/request';

export namespace BizFeedbackApi {
  export interface Message {
    id: string;
    senderOrgId: string;
    senderOrgName: string;
    contactName?: string;
    contactPhone?: string;
    content: string;
    createdAt: string;
    readAt?: string;
    own: boolean;
  }

  export interface Sender {
    orgId: string;
    orgName: string;
    latestContent: string;
    latestAt: string;
    unreadCount: number;
  }
}

const BaseUrl = '/biz/feedback';

function getMyFeedbackThread() {
  return requestClient.get<BizFeedbackApi.Message[]>(`${BaseUrl}/thread`);
}

function getFeedbackSenders() {
  return requestClient.get<BizFeedbackApi.Sender[]>(`${BaseUrl}/senders`);
}

function getCustomerFeedbackThread(customerOrgId: string) {
  return requestClient.get<BizFeedbackApi.Message[]>(`${BaseUrl}/thread/${customerOrgId}`);
}

function sendFeedback(data: { contactName?: string; contactPhone?: string; content: string }) {
  return requestClient.post(BaseUrl, data);
}

function replyFeedback(customerOrgId: string, content: string) {
  return requestClient.post(`${BaseUrl}/${customerOrgId}/reply`, { content });
}

function markFeedbackRead(peerOrgId: string) {
  return requestClient.post(`${BaseUrl}/read/${peerOrgId}`);
}

export {
  getCustomerFeedbackThread,
  getFeedbackSenders,
  getMyFeedbackThread,
  markFeedbackRead,
  replyFeedback,
  sendFeedback,
};
