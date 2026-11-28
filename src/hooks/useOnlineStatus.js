import { useEffect, useState } from 'react';
import { subscribeNetworkStatus } from '../utils/nativeBridge';

export function useOnlineStatus() {
  const [isOnline, setIsOnline] = useState(
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );

  useEffect(() => {
    return subscribeNetworkStatus(setIsOnline);
  }, []);

  return isOnline;
}
