import React from 'react';
import { registerRootComponent } from 'expo';
import { ErrorBoundary, ErrorScreen } from './src/ErrorScreen';

// Load the app lazily so that an error while loading modules shows on screen instead of closing the app.
let Root: React.ComponentType;
try {
  const App = require('./App').default;
  Root = () => React.createElement(ErrorBoundary, null, React.createElement(App));
} catch (e) {
  console.error('Startup error', e);
  Root = () => React.createElement(ErrorScreen, { error: e });
}

registerRootComponent(Root);
