import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ApiClientService } from '@frontend/api-client';
import { CommunicationApiService } from './communication.api.service';

describe('CommunicationApiService', () => {
  const apiClient = {
    getPage: jest.fn(),
    patch: jest.fn(),
    post: jest.fn(),
  };

  beforeEach(() => {
    apiClient.getPage.mockReset();
    apiClient.patch.mockReset();
    apiClient.post.mockReset();
    apiClient.getPage.mockReturnValue(of(null));
    apiClient.patch.mockReturnValue(of(null));
    apiClient.post.mockReturnValue(of(null));

    TestBed.configureTestingModule({
      providers: [
        CommunicationApiService,
        {
          provide: ApiClientService,
          useValue: apiClient,
        },
      ],
    });
  });

  it('maps notification list and read-state endpoints through the shared API client', () => {
    const service = TestBed.inject(CommunicationApiService);

    service.listNotifications({
      page: 1,
      size: 20,
    });
    service.markNotificationRead('notification-1');
    service.markAllNotificationsRead();

    expect(apiClient.getPage).toHaveBeenCalledWith('comm', 'notifications', {
      page: 1,
      size: 20,
    });
    expect(apiClient.patch).toHaveBeenNthCalledWith(
      1,
      'comm',
      'notifications/notification-1/read',
      null,
    );
    expect(apiClient.patch).toHaveBeenNthCalledWith(
      2,
      'comm',
      'notifications/read-all',
      null,
    );
  });

  it('maps conversation queue and creation calls through the communication service', () => {
    const service = TestBed.inject(CommunicationApiService);

    service.listConversations({
      page: 0,
      size: 10,
    });
    service.createConversation({
      teacherId: 'teacher-1',
      parentId: 'parent-1',
      studentId: 'student-1',
      subject: 'Attendance follow-up',
    });

    expect(apiClient.getPage).toHaveBeenCalledWith('comm', 'conversations', {
      page: 0,
      size: 10,
    });
    expect(apiClient.post).toHaveBeenCalledWith('comm', 'conversations', {
      teacherId: 'teacher-1',
      parentId: 'parent-1',
      studentId: 'student-1',
      subject: 'Attendance follow-up',
    });
  });

  it('maps conversation message list and send flows without hardcoding URLs in components', () => {
    const service = TestBed.inject(CommunicationApiService);

    service.listMessages('conversation-1', 2, 15);
    service.createMessage('conversation-1', {
      body: 'Please review the attached update.',
      mediaId: 'media-1',
    });

    expect(apiClient.getPage).toHaveBeenCalledWith(
      'comm',
      'conversations/conversation-1/messages',
      {
        page: 2,
        size: 15,
      },
    );
    expect(apiClient.post).toHaveBeenCalledWith(
      'comm',
      'conversations/conversation-1/messages',
      {
        body: 'Please review the attached update.',
        mediaId: 'media-1',
      },
    );
  });
});
