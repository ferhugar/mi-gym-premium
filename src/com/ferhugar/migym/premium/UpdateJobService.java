package com.ferhugar.migym.premium;
import android.app.job.JobService;
import android.app.job.JobParameters;
public final class UpdateJobService extends JobService {
    private volatile boolean stopped;
    private Thread worker;
    @Override public boolean onStartJob(JobParameters params){
        stopped=false;
        worker=new Thread(()->{
            try{UpdateChecker.Release r=UpdateChecker.fetch(this);if(!stopped)UpdateChecker.notifyUpdate(this,r);}catch(Exception ignored){}
            if(!stopped)jobFinished(params,false);
        },"gym-background-update");worker.start();return true;
    }
    @Override public boolean onStopJob(JobParameters params){stopped=true;if(worker!=null)worker.interrupt();return true;}
}
