import { useEffect, useState } from "react";

export function useLiveRefresh() {
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    const refresh = () => setRevision(value => value + 1);
    window.addEventListener("finance:data-changed", refresh);
    return () => window.removeEventListener("finance:data-changed", refresh);
  }, []);
  return revision;
}
