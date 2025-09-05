package com.linkedin.batch;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemReader;
import org.springframework.batch.item.database.PagingQueryProvider;
import org.springframework.batch.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.batch.item.database.support.SqlPagingQueryProviderFactoryBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

@SpringBootApplication
public class LinkedinBatchApplication {

	public static String[] tokens = new String[] { "order_id", "first_name", "last_name", "email", "cost", "item_id",
			"item_name", "ship_date" };

	public static String ORDER_SQL = "select order_id, first_name, last_name, email, cost, item_id, item_name, ship_date "
			+ "from SHIPPED_ORDER order by order_id";
	
	@Autowired
	private JobRepository jobRepository;

	@Autowired
	public PlatformTransactionManager manager;

	@Autowired
	public DataSource dataSource;
	
	@Bean
	public PagingQueryProvider queryProvider() throws Exception {
		SqlPagingQueryProviderFactoryBean factory = new SqlPagingQueryProviderFactoryBean();
		factory.setSelectClause("select order_id, first_name, last_name, email, cost, item_id, item_name, ship_date");
		factory.setFromClause("from SHIPPED_ORDER");
		factory.setSortKey("order_id");
		factory.setDataSource(dataSource);
		return factory.getObject();
	}

	@Bean
	public ItemReader<Order> itemReader() throws Exception {
		return new JdbcPagingItemReaderBuilder<Order>()
				.dataSource(dataSource)
				.name("jdbcCursorItemReader")
				.queryProvider(queryProvider())
				.rowMapper(new OrderRowMapper())
				.pageSize(10)
				.build();

	}

	@Bean
	public Step chunkBasedStep() throws Exception {
		return new StepBuilder("chunkBasedStep",jobRepository)
				.<Order, Order>chunk(10, manager)
				.reader(itemReader())
				.writer(items -> {
					System.out.println(String.format("Received list of size: %s", items.size()));
					items.forEach(System.out::println);
				}).build();
	}

	@Bean
	public Job job() throws Exception {
		return new JobBuilder("job", jobRepository)
				.start(chunkBasedStep())
				.build();
	}

	public static void main(String[] args) {
		ConfigurableApplicationContext context = SpringApplication.run(LinkedinBatchApplication.class, args);
		JobLauncher jobLauncher = context.getBean(JobLauncher.class);
		Job deliverPackageJob = context.getBean("job", Job.class);

		try {
			JobExecution jobExecution = jobLauncher.run(deliverPackageJob, new JobParameters());
			System.out.println("STATUS :" + jobExecution.getStatus());
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}
}
