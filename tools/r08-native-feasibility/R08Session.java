/** Offline connection lifecycle model. It does not access Bluetooth. */
public final class R08Session {
 enum Phase {STOPPED,CONNECTING,DISCOVERING,READY,QRING_PAUSED,FAILED}
 private long generation,deadline;private int failures;private Phase phase=Phase.STOPPED;private boolean armed;
 public long begin(long now){if(phase==Phase.QRING_PAUSED)throw new IllegalStateException("Resume explicitly after QRing");generation++;phase=Phase.CONNECTING;deadline=now+15000;armed=false;return generation;}
 public boolean connected(long token,long now){if(token!=generation||phase!=Phase.CONNECTING||now>=deadline)return false;phase=Phase.DISCOVERING;deadline=now+10000;return true;}
 public boolean ready(long token,long now){if(token!=generation||phase!=Phase.DISCOVERING||now>=deadline)return false;phase=Phase.READY;failures=0;return true;}
 public boolean arm(long token){if(token!=generation||phase!=Phase.READY)return false;armed=true;return true;}
 public boolean inputAllowed(long token,boolean foreground,boolean selectedDevice){return token==generation&&phase==Phase.READY&&armed&&foreground&&selectedDevice;}
 public void pauseForQring(){generation++;armed=false;phase=Phase.QRING_PAUSED;}
 public void resume(){if(phase==Phase.QRING_PAUSED){phase=Phase.STOPPED;failures=0;}}
 public void stop(){generation++;phase=Phase.STOPPED;armed=false;}
 public long fail(long token){if(token!=generation||phase==Phase.QRING_PAUSED||phase==Phase.STOPPED)return -1;generation++;armed=false;phase=Phase.FAILED;failures++;return failures>6?-1:Math.min(30000,2000L<<(failures-1));}
 public boolean expired(long now){return (phase==Phase.CONNECTING||phase==Phase.DISCOVERING)&&now>=deadline;}
}
