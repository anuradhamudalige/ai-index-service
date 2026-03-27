CREATE OR REPLACE PROCEDURE GET_TCAMPAIGN_VALUES (
  p_cmpn_code IN VARCHAR2,
  p_pol_num IN VARCHAR2
) AS
BEGIN
  SELECT c.CMPN_CODE,
         c.CAMP_IND,
         p.POL_NUM,
         d.DISCOUNT_PCT
  INTO   p_cmpn_code,
         p_cmpn_code,
         p_pol_num,
         p_cmpn_code
  FROM TCAMPAIGNS c
  JOIN TPOLICYS_INFO_SG p ON p.CMPN_CODE = c.CMPN_CODE
  JOIN TCAMPAIGN_DISCOUNTS d ON d.CMPN_CODE = c.CMPN_CODE
  WHERE c.CMPN_CODE = p_cmpn_code
    AND p.POL_NUM = p_pol_num;
END;

