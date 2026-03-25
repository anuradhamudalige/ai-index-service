-------------------------------------------------------------------
-- Script name   :  script.sql
-- Mod. Ref      :  some_ref
-- Mod. Date     :  03/04/2019
-- Mod. By       :  Some Author
-- Mod. Desc.    :  Some Description
-------------------------------------------------------------------



begin
  if pkg_imp_exp_data_sg.export_data(pi_imp_typ   => 1,
                                     pi_job_mode  => 'TABLE',
                                     pi_job_nm    => 'script',
                                     pi_schema_nm => 'CAS',
                                     pi_dump_name => 'script.dmp',
                                     pi_parm_nm   => pkg_imp_exp_data_sg.dynMsgArray
                                                     ('NAME_EXPR',
                                                      'TABLE_CNT',
                                                      'TABLE_NAME1', 'SUBQUERY_WHERE1',
                                                      'TABLE_NAME2', 'SUBQUERY_WHERE2'
                                                     ),
                                     pi_parm_val  => pkg_imp_exp_data_sg.dynMsgArray
                                                     ('IN (''TCOVERAGE_PREMIUMS'',''TCOMMISSION_RATES'')',
                                                      2,
                                                      'TCOVERAGE_PREMIUMS', 'WHERE PLAN_CODE IN
                                                      (''CG101'',''CG102'',''CG103'',''CG104'',''CG105'',''CG151'',''CG152'',''CG153'',''CG154'',''CG155'',
                                                       ''CG201'',''CG202'',''CG203'',''CG204'',''CG205'',''CG251'',''CG252'',''CG253'',''CG254'',''CG255'',
                                                       ''CG991'',''CG992'',''CG993'',''CG994'',''CG995'')',
													                            'TCOMMISSION_RATES', 'WHERE PLAN_CODE IN
                                                      (''CG101'',''CG102'',''CG103'',''CG104'',''CG105'',''CG151'',''CG152'',''CG153'',''CG154'',''CG155'',
                                                       ''CG201'',''CG202'',''CG203'',''CG204'',''CG205'',''CG251'',''CG252'',''CG253'',''CG254'',''CG255'',
                                                       ''CG991'',''CG992'',''CG993'',''CG994'',''CG995'')'
                                                      ),
                                     pi_log_name  => 'S101170_EXP_RATES_CG_20190405.log',
                                     pi_data_dir  => 'DATAEXTRACT_DIR') then
    dbms_output.put_line('export_data successfully.');
  else
    dbms_output.put_line('export_data failed. Refer to import log file in data direcory.');
  end if;
end;
/


