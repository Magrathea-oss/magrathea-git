import { createBrowserApplication } from './browser-app.js';
import { createHalClient } from './hal-client.js';
import { createPreviewRequest } from './preview-request.js';

const halClient = createHalClient({ request: createPreviewRequest() });
const application = createBrowserApplication({ document, window, halClient });

function boot() {
  void application.start();
}

window.addEventListener('DOMContentLoaded', boot);
